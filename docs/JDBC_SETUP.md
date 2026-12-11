# MySQL JDBC setup

BookSphere stores records in MySQL through JDBC. Its schema is in
`database/schema.sql`; it creates the `booksphere` database and separate tables
for books, students, loans, reservations, requests, reviews, fines, notifications,
and audit logs. The tables have typed SQL columns, with book copies stored in
their own table. Java object serialization and the `.dat` files are no longer
used by the application. The app adds a missing `record_index` column to an
existing BookSphere table when it starts, so tables from an older schema can be
read by the current JDBC code. It also migrates records from the previous JSON
`payload` column into the typed columns before removing that legacy column.

1. Install MySQL Server 8.0 or newer and run `mysql -u root -p < database/schema.sql`
   (or let the app create the database and tables on its first connection).
2. Copy `config/database.properties.example` to `config/database.properties` and
   set the URL, user, and password. You can instead set `BOOKSPHERE_DB_URL`,
   `BOOKSPHERE_DB_USER`, and `BOOKSPHERE_DB_PASSWORD` environment variables.
3. Build and run with `./scripts/run.ps1` on Windows, or run `mvn package` then
   `java -jar target/booksphere-1.0.0.jar`. The packaged jar includes the MySQL
   JDBC driver, so it is available at runtime.
   In Eclipse, import or refresh the project as a Maven project so Maven resolves
   the build path before using the Run button.

The MySQL JDBC driver is included by Maven. The old serialized `.dat` files
have been removed. Their contents are not imported automatically.
