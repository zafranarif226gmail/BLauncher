use std::process::Command;

#[test]
fn help_discloses_unimplemented_game_launch() {
    let output = Command::new(env!("CARGO_BIN_EXE_blauncher-next")).arg("--help").output().unwrap();
    assert!(output.status.success());
    let text = String::from_utf8(output.stdout).unwrap();
    assert!(text.contains("NOT implemented"));
    assert!(text.contains("Made by Arif the gamer and other developer"));
}

#[test]
fn demo_is_not_represented_as_real_work() {
    let output = Command::new(env!("CARGO_BIN_EXE_blauncher-next")).arg("--demo-loading").output().unwrap();
    assert!(output.status.success());
    let text = String::from_utf8(output.stdout).unwrap();
    assert!(text.contains("simulated"));
    assert!(text.contains("no Minecraft process was launched"));
    assert!(text.contains("Installing { done: 512, total: 1024 }"));
}

#[test]
fn unknown_option_fails_explicitly() {
    let output = Command::new(env!("CARGO_BIN_EXE_blauncher-next")).arg("--play").output().unwrap();
    assert_eq!(output.status.code(), Some(2));
    assert!(output.stdout.is_empty());
}
