# Smart Parking Lot

A browser-based parking prototype built with HTML, CSS, JavaScript, and a small Java HTTP server. Drivers can view compatible spaces, create reservations, check in and out, and review simulated payments. Administrators can sign in to review activity, edit facility settings, and resolve alerts.

The browser driver flow and Java console demo each use `Car`, `Motorcycle`, `SuvVan`, and `TruckBus` vehicle subclasses. Their overridden methods provide compatible space types and hourly rates; browser rates come from admin settings, while the console uses fixed demo rates. Java payment processing depends on the `FeePolicy` interface, with `Rate` providing its hourly-fee implementation. The browser and Java payment flows use interchangeable `PaymentProcessor` implementations; current processors simulate outcomes and do not connect to real providers. The browser admin can select among standard, short-grace, and extended-grace reservation policies through the `ReservationPolicy` interface. When no compatible space is available, drivers can join the FIFO queue; newly freed spaces are offered to the earliest compatible request.

## Requirements

- Java 11 or newer (a JDK is required to compile `Server.java`)
- A modern web browser

The Java server uses only JDK libraries; no external dependencies are required.

## Run locally

### Run the one-time console flow

Open PowerShell in the project folder and run:

```powershell
Set-Location .\src\java
javac *.java
java ConsoleMain
```

Choose **1** and enter details for a driver and vehicle, select a reservation policy, then enter a second driver of the same vehicle type to demonstrate the FIFO queue. The integrated application registers the drivers and vehicles, reserves and checks in a compatible space, handles the waiting request when the first session ends, and processes payment for both completed sessions. Payment methods are simulated; for cash, enter the amount due or try an insufficient amount once to demonstrate retry. A capacity incident is recorded and resolved when the waiting driver receives the released space. Choose **2** to open the staff view and inspect spaces, reservations, sessions, queue requests, payments, and incidents from the same application records. Staff can update a space status, report an incident, or resolve an incident through the application. Fees are PHP 50/hour for cars, PHP 25/hour for motorcycles, PHP 75/hour for SUVs/vans, and PHP 100/hour for trucks/buses, with a one-hour minimum.

Invalid flow actions, such as blank details, duplicate plates, or no compatible available space, show a clear error and return to the main menu. Invalid numeric choices and cash amounts prompt again without terminating the console.

The console saves parking-flow and staff-action events to `data/parking-records.csv` after each successful action and replays them at startup to restore drivers, reservations, sessions, payments, queue records, space statuses, and incidents. On a first run, it reports that no saved file exists. If the CSV is damaged, it prints a clear load error and starts with empty application data; the next successful action writes a fresh file.

### Run the website

Open PowerShell in the project folder, enter `src\java`, and compile the Java files:

```powershell
Set-Location .\src\java
javac *.java
```

Start the server:

```powershell
java Server
```

Keep that terminal open while using the website. Open these addresses in your browser:

- Driver website: <http://localhost:8080>
- Admin login: <http://localhost:8080/login.html>

To stop the server, press **Ctrl+C** in the terminal.

## Admin demo login

- Username: `admin`
- Password: `admin123`

You can set different demo credentials with the `PARKSIDE_ADMIN_USER` and `PARKSIDE_ADMIN_PASSWORD` environment variables before starting Java. For example, in PowerShell:

```powershell
$env:PARKSIDE_ADMIN_USER = "facilityadmin"
$env:PARKSIDE_ADMIN_PASSWORD = "choose-a-demo-password"
java Server
```

If port `8080` is already in use, set a different port before starting the server:

```powershell
$env:PORT = "8081"
java Server
```

Then visit `http://localhost:8081`.

## Features

- Filter and reserve spaces for Car, Motorcycle, SUV / Van, or Truck / Bus. Each vehicle type has separate compatible parking slots.
- Choose an arrival time and duration, and provide a driver name and license plate when reserving. Reservations not checked in before the configured arrival grace period are cancelled automatically and their spaces are released.
- Simulate vehicle check-in, parking sessions, fees, checkout, and payments. Payment methods include Maya, PayPal, GCash, GoMo, cash, and another e-wallet.
- Configure separate hourly rates for all four vehicle types, the arrival grace period, maximum session, and overtime rules in the admin dashboard.
- Add or remove parking slots, review reservations, active sessions, payments, and alerts, and resolve operational issues.
- Filter payments by today, this week, this month, this year, or all time. Delete individual completed reservation/payment records or clear history in bulk; bulk clearing preserves active reservations and sessions.

All displayed parking rates and payment amounts use Philippine pesos (₱).

Default website rates are ₱2.50/hour for cars, ₱1.25/hour for motorcycles, ₱3.50/hour for SUVs / vans, and ₱4.50/hour for trucks / buses. Administrators can edit each rate in Settings.

## Prototype notes

- Parking records and settings are stored in the browser's `localStorage`. They are specific to that browser profile and are not synchronized between devices. The website does not write parking records to JSON or CSV files; CSV is available as an admin payment export.
- The Java server keeps admin sessions in memory; restarting the server ends active sessions.
- Payment outcomes and parking entry/exit events are simulated. The site does not connect to real payment providers or IoT hardware.
- The included demo credentials are for local demonstration. Use HTTPS, stronger credential management, persistent data storage, and a security review before any public deployment.

## Project files

- `src/html/`: driver and administrator pages
- `src/css/`: shared styling
- `src/js/`: browser interactions and login UI
- `src/java/`: Java model classes and local server
- `docs/proposal.md`: project proposal
- `diagrams/`: driver, staff, and class diagrams

## Folder structure

```text
Smart Parking Lot/
|-- src/
|   |-- html/   Website pages
|   |-- css/    Stylesheets
|   |-- js/     Browser scripts
|   `-- java/   Java classes and server
|-- diagrams/   Draw.io workflow and class diagrams
|-- docs/       Proposal and project documentation
|-- README.md   Setup and usage guide
```
