//! Host-side diagnostic only. Intentionally cannot launch or alter a game installation.
use blauncher_next::{theme, Event, Loading};

fn main() {
    match std::env::args().nth(1).as_deref() {
        Some("--demo-loading") => {
            println!("BLauncher Next — simulated domain-state demo, NOT real installation progress");
            let mut state = Loading::Idle;
            for event in [Event::Begin, Event::Install { total: 1024 }, Event::Progress { done: 512 }, Event::Progress { done: 1024 }, Event::Verified, Event::Prepared] {
                state.apply(event).expect("fixed demonstration sequence is valid");
                println!("{state:?}");
            }
            println!("Ready above means the demo state completed; no Minecraft process was launched.");
        }
        Some("--preview-shell") => {
            let out=std::path::PathBuf::from(std::env::args().nth(2).expect("provide output directory"));
            std::fs::create_dir_all(&out).expect("create preview directory");
            let mut shell=blauncher_next::shell::Shell::default();
            std::fs::write(out.join("checking.ppm"),shell.render().ppm()).unwrap();
            shell.initialize(true);
            std::fs::write(out.join("startup.ppm"),shell.render().ppm()).unwrap();
            shell.tap(200,520);
            std::fs::write(out.join("home.ppm"),shell.render().ppm()).unwrap();
            shell.tap(200,655);
            std::fs::write(out.join("status.ppm"),shell.render().ppm()).unwrap();
            shell.tap(310,655);
            std::fs::write(out.join("about.ppm"),shell.render().ppm()).unwrap();
            println!("Host-rendered shell previews only; not Android screenshots.");
        }
        None | Some("--help") => {
            println!("BLauncher Next — independently authored Rust foundation v0.1.0");
            println!("{}", theme::CREDIT);
            println!("Options: --demo-loading  (simulated state-machine demonstration)");
            println!("Rust Android shell exists; downloader, account authentication, JVM and game renderer integration are NOT implemented.");
        }
        Some(_) => { eprintln!("Unknown option. Use --help."); std::process::exit(2); }
    }
}
