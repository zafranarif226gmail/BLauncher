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
        None | Some("--help") => {
            println!("BLauncher Next — independently authored Rust foundation v0.1.0");
            println!("{}", theme::CREDIT);
            println!("Options: --demo-loading  (simulated state-machine demonstration)");
            println!("Android UI, downloader, account authentication, JVM and renderer integration are NOT implemented.");
        }
        Some(_) => { eprintln!("Unknown option. Use --help."); std::process::exit(2); }
    }
}
