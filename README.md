# Autonomous Drone Security Monitor (TCSS 360 Team Project)

Team Members - Jason Wise, Hamsa Farah, Khalil Ahmednoor

A Java Swing desktop app that simulates a fleet of four drones, detects anomalies
(low battery, sudden altitude drop, sharp turn, GPS location jump), shows them on a
live map, telemetry table and anomaly log, and stores every anomaly in SQLite.

## Requirements
- JDK 17 or later
- IntelliJ IDEA (project files are in `.idea/`)
- Libraries (IntelliJ downloads them from Maven automatically when the project opens):
  - SQLite JDBC driver `org.xerial:sqlite-jdbc:3.46.1.3`
  - JUnit 5 (`org.junit.jupiter:junit-jupiter:5.14.0`, including junit-jupiter-params) for tests

## How to run
1. Open the `TCSS360-TeamProject` folder in IntelliJ (File > Open).
2. If IntelliJ asks, set the Project SDK to JDK 17+ (File > Project Structure > Project).
   If the libraries show as missing, open File > Project Structure > Libraries and click the
   download/refresh button for `xerial.sqlite.jdbc`.
3. Run `model/src/DroneMonitorApp.java` (the `main` method).
4. The database file `data/drone-monitor.db` is created automatically on the first run.

## How to use
- **Menu > Start/Stop Simulation (Ctrl+R):** the drones move on the map and are checked every second.
- **Demo > Force Anomaly:** choose an anomaly type and a drone to trigger that anomaly right away.
- **Filter:** narrow the anomaly log by type or drone ID; Filter > Show All clears it.
- **Menu > Search By Type / Anomaly Query:** search saved anomalies by type, drone ID and date range (yyyy-MM-dd).
- **File > Save Anomaly Log to CSV (Ctrl+S):** export this session's anomalies.
- **Menu > Sound Alerts:** turn the audio alerts on or off.
- **Help > How to Use / About.**

## How to test
- Tests are in `model/test` (JUnit 5): AnomalyServiceTest, AnomalyQueryControllerTest,
  AnomalyRepositoryTimestampTest, CsvExportTest, AudioAlertTest, ForceAnomalyTest.
- In IntelliJ, right-click `model/test` > Run 'All Tests'.

## Documents in this submission
- `UML_Diagram_Final.pdf` - final UML class diagram
- `SRS_Final_v1.0.pdf` - final Software Requirements Specification
- `YouTrack_User_Stories.pdf` - all user stories (finished and unfinished)
- `Git_Commit_History.pdf` - commit history for all team members, all branches
- `Project_Synopsis.pdf` - work breakdown, hours, problems, shortcomings, extra credit

## Weekly notes

Jason Wise  Week 5: This sprint wasn't to bad, I do regret not making the log this way from the beginning but I am glad it is the way it is now cause the code will be a lot
easier to work with as well as build on. I also regret not merging everything as early as monday cause now it's going to be harder to merge everything my teammates added to the project.

Hamsa Farah Week 5: I was able to add to our repository tests. No issues. Main functionality seems to be done. Looking forward to getting the final tests and integration ready.

Khalil Ahmednoor Week 5: I updated the UML class diagram with the anomaly query classes and re-tested the app after Jason's merge into integration. Everything worked, so TCS-29 needed no code changes (see screenshot 09). My only issue was stashing old local changes before switching to the integration branch.

Jason Wise Week 6: This week was mainly finishing any required parts that needed to be put in and was not too bad. The work was hard
but I was able to figure it out after some time.

Khalil Ahmednoor Week 6: Re-tested all tests with Jason's updated features. My issue this week was forgetting to log my hours as I went.
