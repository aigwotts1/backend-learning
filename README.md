# Task Tracker - backend learning

Current milestone: **6 - Kafka events**. Task Tracker publishes completion events to Kafka after commit. The notification service consumes them asynchronously. Compose runs both Java services, PostgreSQL, and one local Kafka broker.

## Explore the APIs with Swagger UI

After `docker compose up --build -d` and application startup, open:

- Task Tracker: http://127.0.0.1:8080/swagger-ui.html
- Notifications: http://127.0.0.1:8081/swagger-ui.html

Use your configured `APP_PORT` or `NOTIFICATION_PORT` if they differ. Each service also exposes its OpenAPI JSON at `/v3/api-docs` and YAML at `/v3/api-docs.yaml`. Springdoc generates this description from controllers, DTOs, validation constraints, and documentation annotations; Swagger UI renders it as an interactive client.

Quick validation check: in Swagger UI, submit POST `/api/tasks` with `{"title":"   "}`. Expect HTTP 400 and an `errors.title` message. After a successful DELETE, expect HTTP 204 with an empty response body.

To exercise the whole flow in your browser:

1. Open the Task Tracker UI and expand **Tasks**.
2. Execute **POST /api/tasks** using its example body. Copy the returned task ID.
3. Execute **GET /api/tasks/{id}**, supplying that ID.
4. Execute **PUT /api/tasks/{id}**, supplying both `title` and `completed`.
5. Execute **PATCH /api/tasks/{id}/complete** to publish a completion event.
6. Open the notification UI and execute **GET /api/notifications**. Repeat after a short wait if Kafka processing has not finished yet.
7. Execute **DELETE /api/tasks/{id}**, then fetch it again to inspect the 404 response.

Request examples are prefilled, and operations show expected success and error responses. These requests act on the running application, so create/update/delete change your actual local task data. Swagger UI covers the REST APIs; Kafka topic, retry, duplicate, and DLT exercises remain in the milestone 6 guide below.

Completion exercise in Swagger UI: execute PATCH `/api/tasks/{id}/complete` twice for the same task without reopening it. Wait for Kafka processing, then execute GET `/api/notifications` and compare entries by `taskId`; that completion should produce one notification. Next, use PUT with both the title and `completed: false`, then complete the task again to observe a second notification for the new completion.

The relevant annotations are `@OpenAPIDefinition` / `@Info` for API metadata, `@Tag` for grouping, `@Operation` for endpoint explanations, `@ApiResponse` for HTTP results, and `@Schema` for field examples. The Springdoc starter is added to each Maven project. Rebuild the Docker images after pulling this change.

## Start with Docker Compose (milestone 4)

Requires Docker Desktop running in **Linux containers** mode with Docker Compose v2. Docker builds the Java app, so this path does not require Java, Maven, or PostgreSQL installed on your host.

From the repository folder in PowerShell:

```powershell
Copy-Item .env.example .env
```

Do this copy only once. Edit `.env` to choose `DOCKER_DB_PASSWORD`, then start:

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f app
```

The first build downloads base images and Maven dependencies. Wait for the application log to say `Started TaskTrackerApplication`, then press Ctrl+C to stop following logs (the containers keep running). Open `http://127.0.0.1:8080/api/tasks`, or use:

```powershell
$task = Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8080/api/tasks -ContentType 'application/json' -Body '{"title":"Learn Docker Compose"}'
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/tasks
```

If port 8080 is occupied, set `APP_PORT=8082` in `.env` and use `http://127.0.0.1:8082` in your API commands. The app still listens on port 8080 inside its container. Shell environment variables override `.env` values, so check `$env:APP_PORT` if a port change is not taking effect.

Compose reads `.env` to substitute values into `compose.yaml`. It passes the resulting database settings into the app container. This differs from running Spring Boot directly, which does not automatically read `.env`. The real `.env` is ignored by Git and excluded from the Docker build context; `.env.example` is the committed template. These settings are for local learning.

### What each file does

| File or concept | Purpose |
| --- | --- |
| `Dockerfile` build stage | Uses Maven and Java 17 to compile and package the app inside Docker |
| `Dockerfile` runtime stage | Copies only the JAR into a Java 17 JRE image and runs as user 10001 |
| `.dockerignore` | Excludes Git files, local secrets, logs, tests, and build outputs from the build context |
| `compose.yaml` | Defines the app, database, connection settings, startup dependency, and storage |
| Image | A reusable template built from the Dockerfile |
| Container | A running instance of an image |
| Compose network | Lets the app find PostgreSQL by its service name `db` |
| Named volume | Stores PostgreSQL files independently of the database container |

`DB_URL=jdbc:postgresql://db:5432/task_tracker` uses **db**, not localhost. Inside the app container, localhost refers to the app container itself. Compose creates a network where `db` resolves to PostgreSQL. The database is not published to a host port, so it can coexist with your installed PostgreSQL server. Only the app port is published, bound to your local machine.

The database health check uses `pg_isready`. `depends_on: condition: service_healthy` waits for it before starting the app. This is startup ordering, not automatic recovery from every future database outage. Flyway creates or checks the schema when the app starts.

The Docker build skips database tests because it has no running database. GitHub Actions runs the full PostgreSQL tests first, then builds the image. A successful image build alone does not prove tests passed. The multi-stage runtime has no Maven, source files, or test credentials, and Java runs with UTC as in earlier milestones.

### Stop, restart, and retain data

```powershell
# Restart only the app; tasks stay in the database.
docker compose restart app

# Remove containers and the network; retain the named database volume.
docker compose down

# Recreate containers using the same data.
docker compose up -d
```

Create a task, run `down`, then `up -d`, wait for startup, and list tasks again. The task should survive. The Compose database starts empty and is separate from the native PostgreSQL database used in earlier milestones; this setup does not move existing tasks between them.

To inspect SQL inside the database container:

```powershell
docker compose exec db psql -U task_tracker -d task_tracker -c "SELECT * FROM tasks ORDER BY id;"
```

After Java code changes, run `docker compose up --build -d`; a plain restart does not rebuild the image. The password initializes PostgreSQL only when the volume is empty. Editing it later in `.env` does not change the existing database user's password; change that password in PostgreSQL as well if you need to rotate it.

For an intentional fresh start, `docker compose down --volumes` deletes this stack's stored database data. Use normal `down` when you want to keep tasks. Keep the Compose project name and folder stable so Compose reuses the same volume.

### Practice before continuing

- Explain image versus container, and why the final image needs Java but not Maven.
- Create a task, recreate the containers with `down` and `up -d`, and verify it survives.
- Change `APP_PORT` and explain host port versus container port.
- Explain why the database URL uses `db` instead of `localhost`.
- Inspect `docker compose ps`, `logs app`, and the SQL query above.
- Explain why a Docker build skips database tests while CI runs them first.

Milestone 5 adds the notification service described below to this Compose stack.

## Native setup (without Docker)

Requires Java 17, Maven, and PostgreSQL 15 or 16. PostgreSQL 15 is already installed on this machine. Open **SQL Shell (psql)** from the Windows Start menu, connect as your PostgreSQL administrator, and run these statements once:

```sql
CREATE USER task_tracker WITH PASSWORD 'choose-your-local-password';
CREATE DATABASE task_tracker OWNER task_tracker;
CREATE USER task_tracker_test WITH PASSWORD 'choose-your-test-password';
CREATE DATABASE task_tracker_test OWNER task_tracker_test;
```

Use your own passwords. The application user owns its database so Flyway can create tables. The test user owns a separate database so tests never write to your application database.

In PowerShell, configure and run the application:

```powershell
$env:DB_PASSWORD = 'choose-your-local-password'
mvn spring-boot:run
```

The default database URL is `jdbc:postgresql://localhost:5432/task_tracker` and username is `task_tracker`. Override `DB_URL` or `DB_USERNAME` if needed. Passwords are environment variables; do not commit them. Spring Boot does not automatically read a `.env` file.

In a second terminal:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/tasks -ContentType 'application/json' -Body '{"title":"Learn PostgreSQL"}'
Invoke-RestMethod -Uri http://localhost:8080/api/tasks
```

Stop the application with Ctrl+C, start it again in the original terminal, and list tasks. Your task should still be there. PostgreSQL must be running whenever you start the app. Maven runs the app and tests with the JVM timezone set to UTC so PostgreSQL connections behave consistently across machines. For a packaged JAR, use `java -Duser.timezone=UTC -jar target/task-tracker-0.0.1-SNAPSHOT.jar`.

## Run tests

Tests require the **separate test database**. With the native PostgreSQL setup above:

```powershell
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5432/task_tracker_test'
$env:TEST_DB_USERNAME = 'task_tracker_test'
$env:TEST_DB_PASSWORD = 'choose-your-test-password'
mvn --batch-mode --no-transfer-progress clean verify
```

The test profile defaults to port **5433**, while the application defaults to **5432**. Set `TEST_DB_URL` as above when using the native server. Do not point tests at your application database.

Optional: use Docker just to provide an isolated local test database, matching CI:

```powershell
docker run --detach --name task-tracker-test --publish 127.0.0.1:5433:5432 --env POSTGRES_DB=task_tracker_test --env POSTGRES_USER=task_tracker_test --env POSTGRES_PASSWORD=local_test_password postgres:16
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5433/task_tracker_test'
$env:TEST_DB_USERNAME = 'task_tracker_test'
$env:TEST_DB_PASSWORD = 'local_test_password'
mvn --batch-mode --no-transfer-progress clean verify
```

Wait until the database is ready (`docker logs task-tracker-test`) before running tests. Afterward, stop the container with `docker stop task-tracker-test`; start it again with `docker start task-tracker-test`. The Docker Compose guide above covers the complete application stack.

The API tests roll back their changes. The persistence tests commit rows, check reads and updates in separate transactions, and clean up their own rows afterward. IDs can have gaps after rollbacks; they are identifiers, not row counts.

## Package structure

Code is grouped by feature (`task`), then by responsibility:

```text
com.aigwotts1.tasktracker
|-- TaskTrackerApplication.java
|-- common/exception/ApiExceptionHandler.java
`-- task
    |-- controller/TaskController.java
    |-- service/TaskService.java
    |-- repository/TaskRepository.java
    |-- entity/TaskEntity.java
    |-- exception/TaskNotFoundException.java
    `-- dto
        |-- CreateTaskRequest.java
        |-- UpdateTaskRequest.java
        `-- Task.java
```

Controllers handle HTTP, services coordinate business logic and transactions, repositories access the database, entities map database rows, and DTOs carry API request/response data. Keep future features alongside `task` with their own folders. The application class remains above these packages so Spring discovers them automatically.

## Understand milestone 2

Read in this order:

1. `db/migration/V1__create_tasks.sql`: the actual SQL table definition.
2. `TaskEntity`: maps Java fields to columns. JPA requires a no-argument constructor. PostgreSQL generates the ID.
3. `TaskRepository`: Spring Data implements this interface, providing `save`, `findAll`, and other database operations.
4. `TaskService`: uses the repository instead of the old map and counter. Transactions define the database unit of work.
5. `Task`: remains a response record, so database mapping stays separate from the JSON API.
6. `application.properties`: connection settings, schema validation, and environment variables.
7. `TaskApiTest` and `TaskPersistenceTest`: API validation and real database persistence checks.

Request flow: HTTP -> controller -> service -> repository -> Hibernate/JDBC -> PostgreSQL. JPA is the mapping API; Hibernate implements it; JDBC communicates with the database. Spring creates and injects the repository.

Flyway applies `V1__create_tasks.sql` on first startup and records it in `flyway_schema_history`. On later starts it sees that V1 already ran. `ddl-auto=validate` checks the mapping without changing tables. For future schema changes, add a V2 migration instead of editing an already-applied V1.

POST `/api/tasks` still returns HTTP 201 with `id`, `title`, and `completed`. GET returns tasks ordered by ID. Invalid titles still return HTTP 400.

## Practice before continuing

- Create a task, restart the app, and confirm it survives.
- Connect SQL Shell to `task_tracker` and run `SELECT * FROM tasks ORDER BY id;`.
- Run `SELECT version, description, success FROM flyway_schema_history;` and explain the row.
- Explain why `TaskEntity` is a class while `Task` is a record.
- Trace how `repository.save` causes an INSERT without handwritten Java SQL.
- Explain why tests use their own database and why rollback can leave gaps in IDs.

Milestone 2 introduced persistence. Continue below for the current milestone.

## Milestone 3: CRUD and error handling

| Method | Endpoint | Body | Successful response |
| --- | --- | --- | --- |
| POST | `/api/tasks` | `{"title":"Learn CRUD"}` | 201 + task, with its URL in `Location` |
| GET | `/api/tasks` | none | 200 + tasks ordered by ID |
| GET | `/api/tasks/{id}` | none | 200 + task |
| PUT | `/api/tasks/{id}` | `{"title":"New title","completed":false}` | 200 + updated task |
| PATCH | `/api/tasks/{id}/complete` | none | 200 + completed task |
| DELETE | `/api/tasks/{id}` | none | 204 with no body |

PUT requires **both** fields; `completed` uses `Boolean` rather than `boolean` in the request record so a missing value can fail `@NotNull` validation. You can reopen a task by sending `completed: false`. PATCH complete changes only completion; repeating it leaves the task complete. A missing task returns 404 for all operations by ID, including deleting it again. Titles must be nonblank and at most 120 characters before trimming.

With the application running, use these PowerShell commands:

```powershell
$task = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/tasks -ContentType 'application/json' -Body '{"title":"Learn CRUD"}'
$taskId = $task.id
Invoke-RestMethod -Uri "http://localhost:8080/api/tasks/$taskId"
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/tasks/$taskId" -ContentType 'application/json' -Body '{"title":"Understand transactions","completed":false}'
Invoke-RestMethod -Method Patch -Uri "http://localhost:8080/api/tasks/$taskId/complete"
Invoke-RestMethod -Method Delete -Uri "http://localhost:8080/api/tasks/$taskId"
```

To inspect an error body, run `curl.exe -i http://localhost:8080/api/tasks/9223372036854775807`. It returns `application/problem+json`, for example:

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Task with ID 9223372036854775807 was not found.",
  "instance": "/api/tasks/9223372036854775807"
}
```

Validation errors return 400 and add an `errors` object such as `{"title":"must not be blank"}`. Malformed JSON and nonnumeric IDs also return 400. `ApiExceptionHandler` extends Spring's `ResponseEntityExceptionHandler`, which supplies standard Problem Detail responses for Spring MVC errors. `@RestControllerAdvice` centralizes that handling so controllers stay focused on HTTP operations. `TaskNotFoundException` communicates a missing task from the service to the handler.

### Transactions and updates

The service loads an entity inside `@Transactional`. That entity is managed by Hibernate. Calling `setTitle` or `setCompleted` changes it in memory; Hibernate detects the change and writes an UPDATE when the transaction commits (dirty checking). A second `repository.save` is unnecessary for this managed entity. Exceptions roll back the transaction. Fetching first also ensures update and delete return 404 for missing tasks.

Lombok generates getters, the protected JPA constructor, and setters only for editable fields. The ID has no setter. Existing table columns already support these operations, so there is no new migration and V1 stays unchanged.

### Practice before continuing

- Create a task and run the entire PowerShell sequence above.
- Observe the `Location` header on POST and the empty body on DELETE.
- Call complete twice, then reopen the task using PUT.
- Leave `completed` out of PUT and inspect the 400 response.
- Request a deleted task and inspect the 404 response.
- Update a task, restart the app, and check that the change survives.
- Explain why updates persist without an explicit `save` call.
- Run the tests using the test database configuration above. MockMvc uses real Spring components and PostgreSQL, while avoiding a network server. Persistence tests separately verify committed changes.

Milestone 4 now packages this same application with Docker; see the guide at the top.

## Milestone 5: a separate notification service (historical HTTP version)

This section explains the previous version in PR #2. Milestone 6 replaces its HTTP delivery with Kafka; follow the current guide below. POST /api/notifications is removed in the Kafka version; GET remains available.

There are now two independent Spring Boot applications in this repository:

| Application | Code | Default host port | Data |
| --- | --- | --- | --- |
| Task Tracker | Root `pom.xml` and `src/` | 8080 | Tasks in PostgreSQL |
| Notification service | `notification-service/` with its own POM and Dockerfile | 8081 | Notifications in memory |

The notification service records a message for inspection. It does not send email or contact anyone. It does not read the Task Tracker database or import its Java classes. The shared contract is JSON over HTTP: `{"taskId":42,"title":"Learn microservices"}`.

### Run and inspect the flow

Use the existing `.env` (do not overwrite it). `.env.example` now also documents `NOTIFICATION_PORT=8081`; Compose uses that default even if your existing `.env` lacks the new setting. Keep `APP_PORT` and `NOTIFICATION_PORT` distinct.

```powershell
docker compose up --build -d
docker compose logs -f app notifications
```

Wait for both applications to start, then use a second terminal:

```powershell
$task = Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8080/api/tasks -ContentType 'application/json' -Body '{"title":"Learn service communication"}'
Invoke-RestMethod -Method Patch -Uri "http://127.0.0.1:8080/api/tasks/$($task.id)/complete"
Invoke-RestMethod -Uri http://127.0.0.1:8081/api/notifications
```

The notification list now includes the completed task's ID, a message, and a receive timestamp. Use your configured host ports if you changed them. `POST /api/notifications` accepts a positive `taskId` and a nonblank title of at most 120 characters; `GET /api/notifications` lists recorded messages.

For native development, start the notification service in its own terminal with `mvn -f notification-service/pom.xml spring-boot:run`. Start Task Tracker using the earlier database setup. Its default notification URL is `http://127.0.0.1:8081`; override `NOTIFICATION_SERVICE_URL` if needed. Run receiver tests separately with `mvn -f notification-service/pom.xml verify` (no database needed).

### Read the code in this order

1. `TaskService`: detects a false-to-true completion transition, through either PATCH or PUT, and publishes a snapshot event.
2. `TaskCompletedEvent`: an ordinary Java record containing the task ID and title. This is an in-process Spring event, not a Kafka message.
3. `TaskCompletionListener`: uses `@TransactionalEventListener(AFTER_COMMIT)` so rolled-back tasks do not trigger HTTP calls.
4. `NotificationClient`: posts JSON to the separate service using Spring's synchronous `RestClient`.
5. `NotificationConfiguration`: provides the base URL and finite connect/read timeouts (1 second / 2 seconds).
6. The receiver's controller, request/response DTOs, and service under `notification-service/src/`.
7. `compose.yaml`: connects the app to `http://notifications:8081` on the internal network. `NOTIFICATION_PORT` changes only the host mapping.

Flow: completion request -> task transaction commits -> local event listener -> HTTP POST -> notification service -> in-memory record.

The listener runs synchronously on the request thread after commit; it is not a background worker. A slow notification request can delay the HTTP response. If an HTTP or connection error occurs, the listener logs a warning and the task remains completed. Repeating completion on an already-complete task does not generate a new event in the ordinary sequential flow. Reopening it with PUT and completing it again represents a new completion and sends another notification.

### Explore failure handling

```powershell
docker compose stop notifications
# Create and complete another task using the API commands above.
# Completion should still succeed, and the task remains completed in PostgreSQL.
docker compose logs --tail 30 app
docker compose start notifications
```

Delivery is **best effort**: no automatic retry, durable queue, deduplication, or recovery of missed notifications. A process crash between commit and send can lose the notification; a timeout can also leave delivery uncertain. Concurrent completion requests can produce duplicates. Notification records disappear when the receiver process restarts, while tasks remain in PostgreSQL. These limitations motivate Kafka and durable delivery in a later milestone.

Compose starts the receiver before the app but does not wait for its application readiness. Check both startup logs before testing. The app tolerates the receiver being unavailable. Task Tracker's health and database ownership remain independent from the receiver.

### Tests and practice

The Task Tracker tests cover the outbound JSON contract, no notification before commit or after rollback, repeated completion, completion through PUT, and successful task persistence during a receiver outage. Receiver tests cover recording/listing notifications and invalid input. CI runs both Maven projects and builds both images.

- Complete a task twice and confirm there is only one notification for that sequential completion.
- Reopen it and complete through PUT; observe a second notification.
- Stop the receiver, complete another task, and explain why completion still succeeds.
- Restart the receiver and explain why failed deliveries are not replayed.
- Explain why the services share an HTTP contract rather than a database or Java entity.
- Compare a local Spring event with the HTTP request that crosses the process boundary.

When ready, say **"I learned milestone 5"**. Next we will introduce Kafka and revisit delivery behavior.

## Milestone 6: Kafka producer and consumer

Use the existing `.env`; do not overwrite it. `KAFKA_PORT` defaults to 9092, alongside `APP_PORT=8080` and `NOTIFICATION_PORT=8081`. Keep these host ports distinct.

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f app notifications kafka
```

Wait for both Java applications to start and for the receiver log to show partition assignment. Then:

```powershell
$task = Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8080/api/tasks -ContentType 'application/json' -Body '{"title":"Learn Kafka"}'
Invoke-RestMethod -Method Patch -Uri "http://127.0.0.1:8080/api/tasks/$($task.id)/complete"
Start-Sleep -Seconds 2
Invoke-RestMethod -Uri http://127.0.0.1:8081/api/notifications
```

Delivery is asynchronous: a successful completion response means the task is committed, not that the receiver has already processed its message. Poll GET if the notification has not arrived yet.

### The message path

Task transaction commits -> local Spring event listener -> Kafka producer -> `task-completed` topic -> notification consumer -> in-memory notification.

The producer sends JSON containing `taskId`, `title`, and a UUID `eventId`. The task ID is the Kafka record key, preserving per-task ordering within its partition. The event ID identifies one completion occurrence and remains the same across producer retries. Reopening and completing a task again generates a new event ID.

| Concept | In this project |
| --- | --- |
| Broker | One Apache Kafka 3.9.1 process, running broker/controller roles in KRaft mode |
| Topic | `task-completed`, a retained log of completion records |
| Partition | Three ordered logs within that topic; order is per partition, not global |
| Producer | Task Tracker's `CompletionEventPublisher` |
| Consumer | Notification service's `CompletionConsumer` with `@KafkaListener` |
| Consumer group | `notification-service`, which tracks its committed offsets |
| Offset | A record's position in a partition; the group remembers where it has processed |
| Dead-letter topic | `task-completed.DLT`, holding rejected or exhausted records for inspection |

The producer requests broker acknowledgements and enables Kafka producer idempotence. This protects against duplicates from producer transport retries, not every application-level duplicate. A send can wait up to 2 seconds for metadata/buffer space; delivery retries are bounded by a 10-second delivery timeout. Async delivery failures are logged.

The consumer disables auto-commit and uses record acknowledgement mode. Successful listener processing makes the record eligible for offset commit. A transient processing failure gets two retries, one second apart; invalid JSON or invalid fields go directly to the DLT. If DLT publication fails, the error handler does not silently treat that record as recovered. There is no automatic DLT replay tool in this milestone.

### Stop the receiver and observe catch-up

```powershell
docker compose stop notifications
# Create and complete a NEW task using the API above while Kafka is still running.
docker compose start notifications
# Wait for the receiver to start and get its partitions, then inspect GET /api/notifications.
```

Kafka retains the new event while the receiver is offline, and the group resumes from its offsets when restarted. `auto-offset-reset=earliest` applies only when the group has no valid committed offset; it does not replay all events on every restart.

Notifications and the deduplication map are still **in memory**. Restarting the receiver clears them, while Kafka retains the group's offsets. Previously processed notifications therefore do not automatically reappear. The catch-up exercise demonstrates NEW events published during downtime, not durable notification storage. Duplicate event IDs are suppressed only during the receiver's current process lifetime.

The broker's named `kafka-data` volume retains its log and group offsets across ordinary container recreation. Normal `docker compose down` keeps both data volumes. `down --volumes` deletes BOTH PostgreSQL task data and Kafka state; use it only for an intentional reset. A single broker with replication factor 1 is a local learning setup, not a highly available deployment.

### Inspect topics, offsets, and dead letters

```powershell
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --describe --topic task-completed
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:19092 --describe --group notification-service

# Deliberately publish malformed JSON to exercise the DLT.
Write-Output 'not-json' | docker compose exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:19092 --topic task-completed

docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:19092 --topic task-completed.DLT --from-beginning --max-messages 1 --timeout-ms 15000
```

DLT records preserve the original payload and include failure metadata in headers. Inspect the app logs for failed producer deliveries and receiver logs for processing failures. The DLT consumer command waits for one record and then exits.

To experiment with duplicate IDs, publish the same JSON twice:

```powershell
$eventId = [guid]::NewGuid().ToString()
$eventJson = @{taskId=999; title='Duplicate delivery experiment'; eventId=$eventId} | ConvertTo-Json -Compress
$eventJson | docker compose exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:19092 --topic task-completed
$eventJson | docker compose exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:19092 --topic task-completed
```

These manual messages are independent of database tasks; the receiver does not query Task Tracker. Expect one new notification for that event ID in the running receiver.

### Networking and native development

Containers use `KAFKA_BOOTSTRAP_SERVERS=kafka:19092`. Native Java processes use `127.0.0.1:9092`, or your `KAFKA_PORT` override. Kafka returns advertised addresses in its metadata, so merely publishing a Docker port is not enough: Compose configures separate internal and host listeners. The host listener is for development on this computer; the local broker uses plaintext.

For native applications, start the broker with `docker compose up -d kafka`, use the earlier PostgreSQL setup for tasks, then run each Maven application in its own terminal. Neither application needs `NOTIFICATION_SERVICE_URL` anymore.

### Remaining delivery limits

The PostgreSQL commit and Kafka publication are NOT one atomic operation. If the app crashes between them, or Kafka remains unavailable past the send timeout, a task can be completed without an event. This milestone logs that gap rather than solving it; a transactional outbox is a later reliability improvement. Exactly-once notification delivery is not claimed. Application-level concurrent completions can still create distinct events, and deduplication is not durable across receiver restarts.

### Tests and practice

Task Tracker tests cover the producer JSON/key contract, transaction transitions, rollback, and producer failures. Receiver tests use a real embedded Kafka broker for valid delivery, duplicate suppression, a transient processing retry, and malformed-message routing to the DLT. They run in CI without an external Kafka container. The PostgreSQL Task Tracker tests still require their separate test database.

- Explain why the task ID is the record key but the event ID is the deduplication key.
- Stop the receiver, complete a new task, restart it, and observe catch-up.
- Inspect the group's offsets and lag before and after processing.
- Send malformed JSON and read it from the DLT.
- Publish an identical event twice and observe one notification.
- Explain why stopping Kafka can still lose a task event despite the database commit succeeding.
- Explain what survives receiver restart versus broker container recreation.

When ready, say **"I learned milestone 6"**. Next is a local Kubernetes deployment.

## GitHub collaboration workflow

Use an issue to describe a milestone, a feature branch to implement it, and a pull request to review its diff and CI results before merging into `main`. Milestone 5 is tracked by issue #1 and PR #2; milestone 6 by issue #3 and PR #4. A description containing `Closes #<issue-number>` links the work and closes the issue when it merges into the default branch. For stacked feature branches, merge the earlier PR first, then retarget the dependent PR to `main`. Reviewing your own diff is useful practice; review contributions on your profile come from submitting reviews of others' pull requests.

## GitHub Actions

`.github/workflows/ci.yml` runs on pushes, pull requests, and manual dispatch. It starts a fresh PostgreSQL 16 service, waits for its health check, sets Java 17, and runs `mvn clean verify`. It also tests `notification-service/pom.xml`. After both test suites pass, it builds both Docker images; it does not publish the image or deploy the app. The password in that workflow is only for its temporary test database. No external database credentials are needed.

Once these changes are pushed, inspect **Actions > Java CI > Build and test**. Future deployment should depend on the test job with `needs: test`. To require passing tests before merging, configure a rule for `main` requiring pull requests and the **Build and test** status check; availability depends on your GitHub plan and repository.

## Roadmap

| Milestone | What we add |
| --- | --- |
| 1 (completed) | Java records, HTTP, JSON, injection, validation, create/list APIs |
| 2 (completed) | PostgreSQL, JPA entities, repositories, Flyway, database tests |
| 3 (completed) | Full CRUD, error handling, transaction behavior |
| 4 (completed) | Dockerfile, Compose, networks, volumes |
| 5 (completed) | Notification microservice and HTTP communication |
| 6 (current) | Kafka task events, retries, duplicate handling |
| 7 | Local Kubernetes deployment, probes, configuration, scaling |
| 8 | Logs, metrics, security basics; CI is already introduced |

Future milestone code will be added as you reach it.
