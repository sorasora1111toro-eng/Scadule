# SCADULE

A simple calendar-based schedule application with a Java Swing desktop app and a Spring Boot web version.

## Features

- Add a schedule with a title and date
- View scheduled items directly in a monthly calendar grid
- Move between previous and next months
- MySQL database shared by the desktop and web applications

## Tech stack

- Java 25
- Swing (desktop UI)
- Spring Boot 4.1.2
- Thymeleaf
- Gradle
- MySQL

## Configure MySQL

Create the database and an application user in MySQL:

```sql
CREATE DATABASE scadule CHARACTER SET utf8mb4;
CREATE USER 'scadule'@'localhost' IDENTIFIED BY 'change-this-password';
GRANT ALL PRIVILEGES ON scadule.* TO 'scadule'@'localhost';
```

Set these environment variables before starting either application:

```powershell
$env:SCADULE_DB_URL = "jdbc:mysql://localhost:3306/scadule?useSSL=false&serverTimezone=Asia/Tokyo"
$env:SCADULE_DB_USERNAME = "scadule"
$env:SCADULE_DB_PASSWORD = "your-password"
```

The URL defaults to the local MySQL instance shown above. The default username is `scadule` and the default password is empty; set the password variable to match the MySQL user you created.

## Migrate existing H2 data

With the MySQL server running and the environment variables configured, run:

```powershell
.\gradlew.bat migrateH2ToMySql
```

The task imports schedules from `data/scheduledb` and, if present, `%USERPROFILE%\ScaduleDesktop\schedules`. It records imported source IDs in MySQL so rerunning the task does not import the same rows again. Keep the original H2 files until you have confirmed the imported schedules.

## Run locally

On Windows:

```powershell
.\gradlew.bat runDesktop
```

Run the command from the project directory. Alternatively, double-click `ScaduleLauncher.vbs` or `ScaduleLauncher.bat`.

## Project structure

- `src/main/java/com/example/demo` - Java application code
- `src/main/resources/templates` - HTML/Thymeleaf views
- `src/main/resources/application.properties` - app configuration

## GitHub sharing

1. Create a new repository on GitHub
2. Run the following from this project directory:

```bash
git remote add origin <your-github-repository-url>
git branch -M main
git push -u origin main
```

I changed file more comfortable.
