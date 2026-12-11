$ErrorActionPreference = "Stop"

mvn package
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

java -jar target/booksphere-1.0.0.jar
