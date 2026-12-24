# CI and container publishing

GitHub Actions runs `mvn verify` with Java 21 and builds the container on pull
requests, pushes to `master`, and manual runs. It activates the test profile,
sets a placeholder model key, and selects Docker API 1.44 for compatibility
with recent Docker versions. The PostgreSQL integration tests use Testcontainers
and require Docker. Live provider tests are not enabled in CI.

After a successful push to `master`, the workflow publishes the image to
`ghcr.io/tany007/signalforge-agent-runtime`, tagged with the commit SHA and
`latest`. It uses `GITHUB_TOKEN` with package write permission; repository and
organization Actions settings must allow the workflow to write packages. The
package's visibility and access are controlled in GitHub Packages. Pull requests
and manual runs do not publish images.

Publishing an image does not deploy or start the application. A deployment must
provide a reachable PostgreSQL database and the required runtime configuration,
including `SIGNALFORGE_LLM_API_KEY`; configure credentials as deployment
secrets rather than embedding them in the image. Spring Boot datasource
properties can be supplied through environment variables such as
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and
`SPRING_DATASOURCE_PASSWORD`. The application listens on port 9000 by default.
