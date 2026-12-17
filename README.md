# Smart Parking Lot

A parking management prototype with a driver website, staff/admin dashboard, and Java console demonstration. Drivers can reserve compatible spaces, check in and out, and use a FIFO waiting queue. Staff can review parking activity and manage facility settings. Payments are simulated; no real payment provider or parking hardware is connected.

## Team and classes

| Team member | Main classes / work |
|---|---|
| Clark Stephen B. Gueta | `User`, `Driver`, `Attendant` |
| Simvile Devanni Z. Ginga | `Administrator`, `ParkingLot`, `ParkingSpace` |
| Justine Mark N. Joven | `Vehicle`, `Car`, `Motorcycle`, `SuvVan`, `TruckBus`, `Reservation`, `ReservationService`, reservation policy classes |
| Jiro G. Lique | `ParkingSession`, `Rate`, `FeePolicy` |
| Ahron G. Sabuezo | `ParkingService`, `ParkingQueue`, `WaitingRequest`, `Payment` |
| Sir Andrei F. Nidea | `Incident`, `PaymentService`, `PaymentProcessor` and simulated processor implementations |

Browser vehicle subclasses are implemented in `src/js/driver.js`. See [`docs/class-ownership.md`](docs/class-ownership.md) for the detailed assignment list.

## Requirements

- JDK 11 or newer
- A modern web browser
- PowerShell (commands below use PowerShell)

The Java server uses only JDK libraries; no extra packages are needed.

## Run the website

From the project folder, compile and start the server:

```powershell
Set-Location .\src\java
javac *.java
java Server
```

Keep the terminal open, then visit <http://localhost:8080>. The admin login is at <http://localhost:8080/login.html> (demo username `admin`, password `admin123`). Press **Ctrl+C** in the terminal to stop the server.

## Run the Java console demo

From the project folder:

```powershell
Set-Location .\src\java
javac *.java
java ConsoleMain
```

Follow the menu prompts to run the parking flow or inspect the staff view. The console stores its demo data in `data/parking-records.csv` relative to the working directory.

## Run the Swing demo

From the project folder, compile and launch the desktop interface:

```powershell
Set-Location .\src\java
javac *.java
java SwingMain
```

Use the Parking flow tab to run the same integrated flow as the console. The Staff status tab displays a table from the same application records. Validation and payment errors appear in dialogs.
