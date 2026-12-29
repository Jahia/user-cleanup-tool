# Tests

End-to-end tests for the `user-cleanup-tool` module, using the `@jahia/cypress` harness.

Two options are available to run the tests, you can either run everything in Docker or only run Jahia in Docker and run the tests using your local node.

### Run all in Docker

Once you have a built test container, the entirety of the tests, from environment provisioning to report generation, can be executed using a single command.

```bash
# Build the test container
> bash ci.build.sh
# Execute the tests
> bash ci.startup.sh
```

This is the exact process used by CI. If you use this method locally, remember that you need to **rebuild the test container** (`bash ci.build.sh`) every time you change something under `tests/`, otherwise your change never makes it into the container.

### Run the tests on a local node

This is the method you will use when developing or debugging a single test.

```bash
# Fetch the necessary javascript dependencies
> yarn
# Run the docker environment, but without the tests
> ./ci.startup.sh notests
# Provision the environment and run the tests headless once
> ./env.run.sh
# Load the environment variables (needed in every new terminal)
> source set-env.sh
> yarn run e2e:debug
```

`baseUrl` is `http://localhost:8080`; the Jahia debug port `8000` (JPDA) is exposed.

## What's covered

The harness does not enable the module on any site. Each spec creates its own permissions and group members, for one user
that exists and for users that never existed, and deletes them at the end.

- `01-userCleanupPage.cy.ts` - the page lists the entries of the missing users only, asks for a confirmation, deletes one
  or several entries, and leaves those of the existing user. It lists nothing, and opens no confirmation, while an
  external provider is unavailable (the answer about the providers is stubbed), or while an LDAP configuration has no
  running provider (a real configuration, while the LDAP module is stopped or absent).
- `02-userCleanupApi-security.cy.ts` - the page and the GraphQL API refuse a user who manages users without being a server
  administrator, and a guest. The server refuses to delete the permission of an existing user or a node of another type,
  and refuses an identifier with a line break.

No external provider is started in this harness, so the suite does not cover a real LDAP directory.
