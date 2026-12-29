# User Cleanup Tool

A Jahia community module that lets a server administrator find and delete the permissions (`jnt:ace` nodes) and the
group memberships (`jnt:member` nodes) of users and groups that no longer exist. For example, they stay in the
repository after a user is removed from an LDAP directory.

## Requirements

- Jahia 8.2.3.11 or later.
- The `app-shell` module, version 4.1.0 or later. Jahia 8.2.3.x ships an earlier one, so install it from the Jahia
  store first. Without it, the module does not start.

You do not have to activate the module on a site.

## Where to find it

Open **Administration → Server → Users and Roles → User Cleanup**.

Versions up to 2.4 had a page in the Jahia tools (`/tools`) instead. That page no longer exists: the access to `/tools`
does not give access to the new page, which needs the `admin` permission of the server administrators.

## Before you delete

A user looks missing when Jahia cannot find it, so the external providers (LDAP and others) matter:

- **A provider that is started but unavailable**: the page lists and deletes nothing until it is available again.
- **A provider that is stopped**: Jahia does not know it any more, so the module cannot detect it. Its users and groups
  look missing. **Check that every external provider of your server is in the list at the top of the page.**

You cannot undo a deletion.

## What is listed

Only the `default` workspace is checked.

| Entry | Listed when | Never listed |
| --- | --- | --- |
| Permission (`jnt:ace`, and its subtype `jnt:externalAce`) | Its user or its group exists neither on the server nor on the site of the node | The entries of `guest`, of the root user and of the groups that Jahia protects, such as `users` or `privileged` |
| Group member (`jnt:member`) | The user or the group that it refers to does not exist, or it refers to nothing | A member that is an existing user or an existing group |

An entry that cannot be checked, because the repository gives an error, is not listed. The server log gives the reason.

## GraphQL API

The page uses this API, and a script can use it too. Every field needs the `admin` permission.

```graphql
query {
  userCleanup {
    providers { type key mountPoint isAvailable }
    orphans(kind: ACE, offset: 0, limit: 25) {
      entries { id name path nodeType reference }
      hasMore
    }
  }
}

mutation {
  userCleanup {
    deleteOrphans(ids: ["<id of an entry>"]) { id path status }
  }
}
```

`kind` is `ACE` or `MEMBER`. A page has 100 entries at most, and a deletion too.

The server checks each entry again before it deletes it, whatever the list showed. Each entry has its own `status`:

| Status | Meaning |
| --- | --- |
| `DELETED` | The entry is deleted |
| `NOT_FOUND` | No node has this identifier, or it is already deleted. The deletion of a permission can also delete the `jnt:externalAce` nodes that Jahia made from it |
| `WRONG_TYPE` | The node is neither a permission nor a group member |
| `NOT_ORPHAN` | The user or the group exists, or it cannot be checked |
| `PROVIDER_UNAVAILABLE` | An external provider is unavailable |
| `FAILED` | The repository gave an error. The server log gives the reason |

A refused call has a stable `code` in the `extensions` of the error: `PROVIDER_UNAVAILABLE`, `INVALID_PAGE`,
`INVALID_SELECTION` or `READ_FAILED`.

The server log keeps each deletion, with the user who asked for it, the path of the node and the missing user or group.

## Build and test

You need JDK 11 or later and Maven. Maven installs Node.js and Yarn for the interface.

```bash
mvn clean install   # runs the Java and the interface unit tests, and packages the module
yarn lint           # checks the interface code
yarn test           # runs the interface unit tests only
```

See [tests/README.md](tests/README.md) for the end-to-end tests.
