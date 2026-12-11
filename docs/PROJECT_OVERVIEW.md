# BookSphere project overview

## Features

- Admin: book and student records, reports, acquisition and student request
  approvals, audit history, circulation, reservations, and fine management.
- Student: profile and catalog search, borrow and return requests, reservations,
  acquisition requests, notifications, and fine viewing/payment.
- Persistence: MySQL accessed through JDBC with typed columns; table setup is
  in `database/schema.sql`.

## Java concepts used

- **OOP and encapsulation:** model classes keep fields private and expose methods
  for validated state changes. `Student` and `Librarian` extend `User`.
- **Abstraction and polymorphism:** DAOs separate persistence from business
  services. `FineCalculationPolicy` lets the fine calculation strategy vary;
  `Fine` implements `Comparable` for sorting, and `Student` overrides `getRole`.
- **Collections:** services and DAOs use `List`/`ArrayList` for records and
  `Map`/`HashMap`/`LinkedHashMap` for indexes and grouped reports. The overdue
  monitor uses a `Set` to avoid duplicate alerts.
- **Exception handling:** domain errors are represented by checked exceptions;
  persistence uses `DataAccessException`. Menus catch errors at the action
  boundary and keep the application usable after invalid input.

## Verification status

Run `mvn clean test` to compile the source and execute tests. A MySQL server is
required for end-to-end checks of database-backed features. See `JDBC_SETUP.md`
for configuration and startup instructions.
