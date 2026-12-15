# Theater

A Kotlin Spring Boot application for checking if a seat in a theater is
available. The seats are stored in an H2 database using Spring Data JPA.

## Requirements

* JDK 21

Maven is included through the Maven Wrapper (`mvnw`), so no separate
installation is needed.

Versions used in the project:

* Spring Boot 4.2.0
* Kotlin 2.4.21
* H2 database (file based)

## Run the app

### Windows

```
.\mvnw.cmd spring-boot:run
```

### Mac/Linux

```
chmod +x mvnw
./mvnw spring-boot:run
```

The application runs on http://localhost:8080.

## Test the application

### 1. Create the seats

Open http://localhost:8080/bootstrap in your browser.

This saves all 540 seats (15 rows, 36 seats per row) to the database and
shows the start page. Run it only once, since the database is saved to the
file `theater.mv.db` and is kept between restarts.

### 2. Check the database

Open http://localhost:8080/h2-console and log in with:

* JDBC URL: `jdbc:h2:file:./theater`
* User Name: `sa`
* Password: (empty)

Run:

```sql
SELECT *
FROM SEATS;
```

All 540 seats should be shown, each with a generated ID.

### 3. Check a seat

Open http://localhost:8080/, choose a seat number and a row, and click
"Check availability". The result is shown below the form, for example:

```
Seat A-1 $16.5 (Restricted View) is available
```

### Reset the database

Stop the application and delete `theater.mv.db` in the project folder.
Then start the application and run `/bootstrap` again.

## Answers

The answers to the questions are in [answers.md](answers.md).