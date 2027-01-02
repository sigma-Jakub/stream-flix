# StreamFlix

StreamFlix is a streaming service system for films and series. It consists of a
REST API (Java, Spring Boot), a MariaDB database and a web application
(HTML, CSS, JavaScript). The project is containerized using Docker.

## Requirements

- Docker Desktop, installed and running
- Git, to clone the repository (or download it as a ZIP)

Java, Maven and MariaDB do not need to be installed. Every component is built
and started inside its own container.

## Start

From the root of the repository:

```powershell
docker compose up -d --build
```

The first start might take some time, because images and dependencies are
downloaded. Run the same command again after pulling new code, so the images
are rebuilt with the latest version.

This does not update a database that already exists. If the new code changed
anything in `database/init`, apply the relevant SQL update or use
[Reset the database](#reset-the-database) for disposable test data.

When everything is running, open http://localhost:3000

Check the status of the containers with:

```powershell
docker compose ps
```

## Stop

```powershell
docker compose down
```

This stops and removes the containers. The database data is kept.

## Update an existing database for profiles

For a database that already has the project schema and API user, start the
containers as above, wait for the database to be healthy, then run this once
from the repository root in PowerShell. This updates only the profile views,
procedures and grants. It keeps existing accounts and profiles.

```powershell
Get-Content -Raw database/init/03_profiles.sql | docker compose exec -T db mariadb -uroot -proot streamflix
```

This uses the default local database credentials. Fresh databases already run
this script during startup.

Log in with a seeded account holder and open **Manage profiles**. Create a
profile, edit it and reopen **Preferences** to check saved filters. The real
API stores an optional image URL. Leaving it blank removes the image.
Deleting a profile also removes its preferences, watch list and viewing
history. Each account must keep its last profile.

## Reset the database

```powershell
docker compose down -v
docker compose up -d --build
```

`down -v` also deletes the database volume, so all data is removed. On the
next start, the scripts in `database/init` run again and build the database
from scratch.

The scripts in `database/init` only run when the database volume is empty.
Rebuilding containers keeps the old database until you apply the relevant
SQL updates or reset it. Only reset if you can discard all local data.

## Adding SQL scripts

- The scripts in `database/init` run once, in alphabetical order, with the
  root account. The number in front of the name sets the order, for example
  `01_schema.sql` before `02_views.sql`.
- A script can only use tables, views and procedures from scripts with a
  lower number.
- If one script fails, the database container stops and `docker compose up`
  fails. Reset the database and start it again to test every change before
  opening a pull request.

## Ports

| Service  | Address               | Variable   |
| -------- | --------------------- | ---------- |
| Web app  | http://localhost:3000 | `WEB_PORT` |
| API      | http://localhost:8080 | `API_PORT` |
| Database | localhost:3306        | `DB_PORT`  |

If a port is already in use, set another one in a `.env` file in the
repository root, for example `API_PORT=8081`.

## Connecting to the database

We recommend the Database tool window in IntelliJ IDEA Ultimate, which has
DataGrip built in (free with a JetBrains student licence). Any other database
client that supports MariaDB works as well.

| Field    | Value                           |
| -------- | ------------------------------- |
| Type     | MariaDB                         |
| Host     | localhost                       |
| Port     | 3306 (or the `DB_PORT` you set) |
| Database | streamflix                      |
| User     | root                            |
| Password | root                            |

TODO: add the accounts for the internal roles (junior, mid-level, senior).

## Test accounts

`database/init/05_test_data.sql` adds these accounts when the database is created.
The passwords are stored as BCrypt hashes in the SQL file.
Logging in through the app still needs the authentication endpoints.

| Email                       | Role            | Password      | Test case                                        |
| --------------------------- | --------------- | ------------- | ------------------------------------------------ |
| trial@example.test          | account_holder  | StreamFlix1!  | active trial with 5 days left                    |
| unverified@example.test     | account_holder  | StreamFlix1!  | account not verified yet                         |
| paid@example.test           | account_holder  | StreamFlix1!  | active HD plan with paid and open payments       |
| loginblocked@example.test   | account_holder  | StreamFlix1!  | login blocked for 15 minutes                     |
| paymentblocked@example.test | account_holder  | StreamFlix1!  | payment blocked, failed payment from 20 days ago |
| manager@example.test        | content_manager | ManagerPass1! | content manager account                          |
| invited@example.test        | account_holder  | StreamFlix1!  | invited account that already received a discount |
| inviter@example.test        | account_holder  | StreamFlix1!  | inviter that already received a discount         |
| deactivated@example.test    | account_holder  | StreamFlix1!  | deactivated account                              |
| trialended@example.test     | account_holder  | StreamFlix1!  | trial ended, no paid plan                        |

The dates are based on when the script runs. The temporary login block ends
15 minutes after loading the data.

The data also includes kid and adult profiles, a series with two available
seasons, paid, open and failed payments, every invitation status and a
EUR 2 monthly discount for 3 months for both linked accounts.

Completed viewings are included to test the watch list triggers.
To reload the data, follow the reset steps above. This deletes your local database data.

## Coverage report

TODO: add how to run the tests and open the JaCoCo report
(`api/target/site/jacoco/index.html`).
