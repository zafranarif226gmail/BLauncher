use blauncher_next::shell::*;

#[test]
fn startup_requires_real_initialization_and_explicit_continue() {
    let mut shell=Shell::default();shell.tap(200,520);assert_eq!(shell.page,Page::Startup);
    shell.initialize(true);assert_eq!(shell.startup,Startup::Ready);assert_eq!(shell.page,Page::Startup);
    shell.tap(200,520);assert_eq!(shell.page,Page::Home);
}
#[test]
fn storage_failure_never_enters_home() {
    let mut shell=Shell::default();shell.initialize(false);shell.tap(200,520);
    assert_eq!(shell.startup,Startup::Failed);assert_eq!(shell.page,Page::Startup);
}
#[test]
fn navigation_and_back_work_without_game_or_network() {
    let mut shell=Shell::default();shell.initialize(true);shell.tap(200,520);
    shell.tap(200,650);assert_eq!(shell.page,Page::Status);
    shell.tap(300,650);assert_eq!(shell.page,Page::About);
    assert!(shell.back());assert_eq!(shell.page,Page::Home);assert!(!shell.back());
    shell.tap(399,650);assert_eq!(shell.page,Page::Home);
}
#[test]
fn view_mapping_rejects_bars_nan_and_outside_points() {
    for (w,h) in [(400,760),(1080,1920),(1920,1080),(800,1200)] {
        let v=Viewport::fit(w,h).unwrap();
        assert_eq!(v.point(v.x as f32,v.y as f32),Some((0,0)));
        assert!(v.point((v.x+v.width) as f32,v.y as f32).is_none());
        assert!(v.point(f32::NAN,5.).is_none());assert!(v.point(-1.,5.).is_none());
        let (x,y)=v.point((v.x+v.width/2) as f32,(v.y+v.height/2) as f32).unwrap();
        assert!((199..=201).contains(&x));assert!((379..=381).contains(&y));
    }
    assert!(Viewport::fit(0,760).is_none());assert!(Viewport::fit(9000,760).is_none());
}
#[test]
fn every_page_and_failure_can_render_with_logo_and_credit() {
    let mut shell=Shell::default();let mut frames=Vec::new();
    for state in [Startup::Checking,Startup::Ready,Startup::Failed] {
        shell.startup=state;
        for page in [Page::Startup,Page::Home,Page::Status,Page::About] {
            shell.page=page;let frame=shell.render();assert_eq!(frame.pixels.len(),WIDTH*HEIGHT);
            assert!(frame.ppm().starts_with(b"P6\n400 760\n255\n"));
            frames.push(frame.pixels);
        }
    }
    assert_ne!(frames[0],frames[4]);assert_ne!(frames[4],frames[8]);
    assert_ne!(frames[1],frames[2]);assert_ne!(frames[2],frames[3]);
    // Logo identical across every page and initialization status.
    for frame in &frames[1..] {for row in 68..164 {assert_eq!(&frame[row*WIDTH+152..row*WIDTH+248],&frames[0][row*WIDTH+152..row*WIDTH+248]);}}
}
