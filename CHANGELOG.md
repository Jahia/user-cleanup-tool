# Changelog

All notable changes to the user-cleanup-tool module are documented in this file.

## [Unreleased]

### Changed
- **The tool moves from the Jahia tools (`/tools`) to the administration.** Open
  **Administration → Server → Users and Roles → User Cleanup**. The page needs the `admin` permission of the server
  administrators: the access to `/tools` is no longer enough. It is available in English, French and German, and asks
  for a confirmation before each deletion.
- **The module now requires Jahia 8.2.3.11 and `app-shell` 4.1.** Install `app-shell` 4.1.0 or later first: Jahia
  8.2.3.x ships an earlier version.
- **Nothing is listed or deleted while an external provider is unavailable.** The tool only showed a warning before, and
  still listed the users of that provider as missing. Each registered provider must be mounted, be available and give at
  least one user or group, before and after the check of the entries. An LDAP configuration without running provider, and a
  stopped module whose provider this server used, count as unavailable.
- **One request checks 5000 entries at most.** The page says when the check is not complete, and goes on from there.

### Added
- **A GraphQL API**, `userCleanup`, on `Query` and `Mutation`. It lists the external providers and the entries of missing
  users and groups, and deletes chosen entries.
- **The server log says who deleted an entry**, and which user or group the entry referred to.

### Removed
- **The `cleanup-users.jsp` page of the Jahia tools.**

### Security
- **The server checks each entry again before it deletes it.** Only a permission or a group membership can be deleted, and
  its user or group must be missing in two lookups, so that one error of a directory does not delete the entries of its
  users.

### Fixed
- **A user or a group whose name contains `u:` or `g:` is no longer listed as missing.** For example, the permissions of
  the group `blog:editors` were listed although the group existed.
- **A group member that cannot be read is no longer listed as missing.** Every error of the repository was taken for a
  missing user.
- **The permissions of `guest`, of the root user and of `site-administrators` are never listed**, even when the lookup
  fails.
- **The permissions outside the sites are checked as Jahia applies them**: with the users and groups of `systemsite`, and
  of every site for the root node and `/sites`. They were listed as missing.
- **A stale search index no longer makes a user or a group look missing.** Its node is also read by its path.
- **The group cache of the LDAP module is emptied before a check.** The tool used a wrong name for it. The caches are now
  emptied on the current cluster node only.
