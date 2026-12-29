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

- **A provider that is unavailable**: the page lists and deletes nothing until every provider is available. A provider
  hides its errors, so the module accepts it only when it is mounted, says that it is available, and gives at least one
  user or group. A provider that Jahia unmounted after some errors stays in the list, as unavailable.
- **An LDAP configuration without provider**, for example because the LDAP module is stopped: the page lists and deletes
  nothing. Start the module, or remove the configuration (`org.jahia.services.usermanager.ldap-*.cfg`) if the directory no
  longer exists. The module reads the names of the configurations, never their values.
- **Another stopped module that can have a provider**: the page lists and deletes nothing when this server used an external
  provider that is not running. Start the module, or uninstall it if its users no longer exist. A server that never had an
  external provider is not concerned.
- **A provider that left no trace**, for example because its module was uninstalled: the module cannot detect it, and its
  users and groups look missing. **Check that every external provider of your server is in the list at the top of the page.**

The status of a provider is one of these:

| Status | Meaning |
| --- | --- |
| `AVAILABLE` | It answers, and gives at least one user or group |
| `NOT_MOUNTED` | It is registered, but Jahia did not mount it or unmounted it |
| `NOT_AVAILABLE` | It does not answer |
| `NO_ENTRY` | It gives no user, or no group, at all. This also blocks the tool for a directory that has a group configuration but no group: remove that configuration |
| `CONFIGURATION_WITHOUT_PROVIDER` | It is an LDAP configuration that has no running provider. The key is the name of its file, or else its PID |
| `MODULE_STOPPED` | It is a stopped module, and an external provider that this server used is not running. The key is the name of the module |

You cannot undo a deletion.

## What is listed

Only the `default` workspace is checked.

| Entry | Listed when | Never listed |
| --- | --- | --- |
| Permission (`jnt:ace`, and its subtype `jnt:externalAce`) | Its user or its group exists neither on the server nor on the site of the node. Outside the sites, the site is `systemsite`; for the root node and `/sites`, it is any site | The entries of `guest`, of the root user and of the groups of Jahia, such as `users`, `privileged` or `site-administrators` |
| Group member (`jnt:member`) | The user or the group that it refers to does not exist, or it refers to nothing | A member that is an existing user or an existing group |

An entry is listed or deleted only when its user or group is missing in two lookups, with a check of the external
providers before and after. An entry that cannot be checked, because the repository gives an error, is not listed. The
server log gives the reason.

One request checks 5000 entries at most. When the repository has more, the page says how many entries are checked, and
**Next** goes on from there: an empty page is not the end of the list.

## GraphQL API

The page uses this API, and a script can use it too. Every field needs the `admin` permission.

```graphql
query {
  userCleanup {
    providers { type key mountPoint isAvailable state }
    orphans(kind: ACE, offset: 0, limit: 25) {
      entries { id name path nodeType reference }
      nextOffset
    }
  }
}

mutation {
  userCleanup {
    deleteOrphans(ids: ["<id of an entry>"]) { id path status }
  }
}
```

`kind` is `ACE` or `MEMBER`. A page has 100 entries at most, and a deletion too. `offset` is a position among all the
entries of this kind: give the `nextOffset` of the page before. It is null when every entry is checked.

The server checks each entry again before it deletes it, whatever the list showed. Each entry has its own `status`:

| Status | Meaning |
| --- | --- |
| `DELETED` | The entry is deleted |
| `NOT_FOUND` | No node has this identifier, or it is already deleted. The deletion of a permission can also delete the `jnt:externalAce` nodes that Jahia made from it |
| `WRONG_TYPE` | The node is neither a permission nor a group member |
| `NOT_ORPHAN` | The user or the group exists, or it cannot be checked |
| `PROVIDER_UNAVAILABLE` | An external provider is unavailable. Nothing of the request is deleted |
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
