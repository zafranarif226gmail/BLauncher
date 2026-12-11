use blauncher_next::*;
use std::path::Path;

fn path(s: &str) -> RelativePath { RelativePath::new(s).unwrap() }
fn artifact(name: &str, bytes: u64) -> Artifact {
    Artifact { destination: path(name), bytes, sha256: Sha256::parse(&"ab".repeat(32)).unwrap() }
}
fn spec() -> LaunchSpec {
    LaunchSpec { instance: InstanceId::new("vanilla-1_21").unwrap(), runtime: Runtime { java_major: 21, abi: Abi::Arm64 }, required_java: 21, device_abi: Abi::Arm64,
        max_memory_mib: 2048, available_memory_mib: 4096, main_class: "net.minecraft.client.main.Main".into(), classpath: vec![path("versions/client.jar"), path("libraries/example.jar")] }
}

#[test]
fn identifiers_are_not_paths() {
    for value in ["", "..", "a/b", "a\\b", "../world", "a:b", "a\n", "a b", "😀"] { assert!(InstanceId::new(value).is_err(), "{value:?}"); }
    assert!(InstanceId::new(&"a".repeat(65)).is_err());
    assert!(InstanceId::new("My-World_2").is_ok());
}
#[test]
fn traversal_absolute_and_portable_aliases_rejected() {
    for value in ["", "/absolute", "../escape", "a/../escape", "a/./b", "a//b", "a/", "C:/x", "a\\b", "a\0b", "a\nb", "a:stream", "a./b", "a /b", "aux.txt", "a/COM1.dat", "lpt9", "a?b"] {
        assert!(RelativePath::new(value).is_err(), "{value:?}");
    }
    assert_eq!(path("assets/ab/hash").under(Path::new("/app")), Path::new("/app/assets/ab/hash"));
    assert!(RelativePath::new(&"a".repeat(1025)).is_err());
}
#[test]
fn sha256_strict_parse_and_external_digest_match() {
    let hash = Sha256::parse(&"Ab".repeat(32)).unwrap();
    assert!(hash.matches(&[0xab;32])); assert!(!hash.matches(&[0;32]));
    for value in ["a".repeat(63), "z".repeat(64), "a".repeat(65), "é".repeat(32)] { assert!(Sha256::parse(&value).is_err()); }
}
#[test]
fn installation_plan_has_checked_staging_budget() {
    let plan = InstallPlan::new(vec![artifact("a.jar",10),artifact("b.jar",20)],60).unwrap();
    assert_eq!(plan.total_bytes(),30); assert_eq!(plan.artifacts().len(),2);
    assert!(InstallPlan::new(vec![artifact("a",30)],59).is_err());
    assert!(InstallPlan::new(vec![artifact("a",u64::MAX)],u64::MAX).is_err());
    assert!(InstallPlan::new(vec![artifact("a",u64::MAX),artifact("b",1)],u64::MAX).is_err());
    assert!(InstallPlan::new(vec![artifact("a",0)],100).is_err());
    assert!(InstallPlan::new(vec![],100).is_err());
}
#[test]
fn destination_collisions_include_file_directory_aliases() {
    for pair in [("A.jar","a.jar"),("libraries/a","libraries/a/b.jar"),("a/b/c","a")] {
        assert!(InstallPlan::new(vec![artifact(pair.0,1),artifact(pair.1,1)],10).is_err());
    }
}
#[test]
fn runtime_requires_explicit_java_and_abi_match() {
    let runtime = Runtime { java_major:21, abi:Abi::Arm64 };
    assert!(runtime.validate(21,Abi::Arm64).is_ok());
    assert!(runtime.validate(17,Abi::Arm64).is_err());
    assert!(runtime.validate(21,Abi::X86_64).is_err());
    assert!(Runtime { java_major:7,abi:Abi::Arm64 }.validate(7,Abi::Arm64).is_err());
}
#[test]
fn launch_plan_is_arguments_not_a_shell_command() {
    let plan=spec().plan(Path::new("/data/blauncher/instances")).unwrap();
    assert_eq!(plan.arguments, ["-Xmx2048M","-cp","/data/blauncher/instances/vanilla-1_21/versions/client.jar:/data/blauncher/instances/vanilla-1_21/libraries/example.jar","net.minecraft.client.main.Main"]);
    assert_eq!(plan.working_directory,Path::new("/data/blauncher/instances/vanilla-1_21"));
    assert!(spec().plan(Path::new("relative")).is_err());
    assert!(spec().plan(Path::new("/data/bad:root")).is_err());
}
#[test]
fn memory_and_class_name_validation() {
    for amount in [0,255,3585,16385,u32::MAX] { let mut s=spec();s.max_memory_mib=amount;assert!(s.plan(Path::new("/app")).is_err()); }
    for class in ["", "-jar", "Main;rm", "a..b", "a.0b", "Main\n", "a/b"] { let mut s=spec();s.main_class=class.into();assert!(s.plan(Path::new("/app")).is_err()); }
    let mut s=spec();s.classpath.clear();assert!(s.plan(Path::new("/app")).is_err());
    let mut s=spec();s.available_memory_mib=200;assert!(s.plan(Path::new("/app")).is_err());
}
#[test]
fn loading_cannot_become_ready_before_verified_and_prepared() {
    let mut s=Loading::Idle;assert!(s.apply(Event::Prepared).is_err());
    s.apply(Event::Begin).unwrap();assert!(s.apply(Event::Install{total:0}).is_err());
    s.apply(Event::Install{total:100}).unwrap();
    assert!(s.apply(Event::Verified).is_err());
    s.apply(Event::Progress{done:40}).unwrap();
    let old=s.clone();assert!(s.apply(Event::Progress{done:39}).is_err());assert_eq!(s,old);
    assert!(s.apply(Event::Progress{done:101}).is_err());
    s.apply(Event::Progress{done:100}).unwrap();assert!(s.apply(Event::Prepared).is_err());
    s.apply(Event::Verified).unwrap();s.apply(Event::Prepared).unwrap();assert_eq!(s,Loading::Ready);
}
#[test]
fn cancelled_and_failed_work_requires_explicit_restart() {
    let mut s=Loading::Idle;assert!(s.fail("failure").is_err());s.apply(Event::Begin).unwrap();
    s.apply(Event::Cancel).unwrap();assert_eq!(s,Loading::Cancelled);
    assert!(s.apply(Event::Prepared).is_err());s.apply(Event::Begin).unwrap();s.fail("safe error").unwrap();
    assert_eq!(s,Loading::Failed("safe error".into()));s.apply(Event::Begin).unwrap();assert_eq!(s,Loading::Checking);
}
#[test]
fn terminal_state_is_not_reset_by_stale_progress() {
    for mut s in [Loading::Ready,Loading::Cancelled,Loading::Failed("network unavailable".into())] {
        let old=s.clone();assert!(s.apply(Event::Progress{done:1}).is_err());assert_eq!(s,old);
    }
}
#[test]
fn approved_identity_is_preserved() {
    assert_eq!(theme::BACKGROUND,"#001e15");assert_eq!(theme::ACCENT,"#12b87b");
    assert_eq!(theme::CREDIT,"Made by Arif the gamer and other developer");
}
