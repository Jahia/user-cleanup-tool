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
  still listed the users of that provider as missing.

### Added
- **A GraphQL API**, `userCleanup`, on `Query` and `Mutation`. It lists the external providers and the entries of missing
  users and groups, and deletes chosen entries.
- **The server log says who deleted an entry**, and which user or group the entry referred to.

### Removed
- **The `cleanup-users.jsp` page of the Jahia tools.**

### Security
- **The server checks each entry again before it deletes it.** The former page deleted any path that it received, whatever
  the type of the node and whether its user existed or not.

### Fixed
- **A user or a group whose name contains `u:` or `g:` is no longer listed as missing.** For example, the permissions of
  the group `blog:editors` were listed although the group existed.
- **A group member that cannot be read is no longer listed as missing.** Every error of the repository was taken for a
  missing user.
- **The permissions of `guest` and of the root user are never listed**, even when the user lookup fails.
