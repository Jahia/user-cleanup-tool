package org.jahia.modules.usercleanuptool.service;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.jcr.ItemNotFoundException;
import javax.jcr.RepositoryException;

import org.apache.commons.lang3.StringUtils;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.sites.JahiaSitesService;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tells whether an entry refers to a user or group that no longer exists. An entry that cannot be checked is
 * never an orphan, because the answer allows its deletion.
 *
 * <p>The answer is not a proof while an external provider fails: its users and groups look missing, for the access
 * control entries and for the members, and nothing in the result of a lookup tells it. The caller must check the
 * providers with {@link ExternalProviderRegistry}, and ask twice.
 */
class OrphanDetector {

    private static final Logger logger = LoggerFactory.getLogger(OrphanDetector.class);
    private static final String USER_PREFIX = "u:";
    private static final String GROUP_PREFIX = "g:";
    private static final String SITES = JahiaSitesService.SITES_JCR_PATH + "/";
    private static final String ROOT_ACL = "/j:acl/";
    private static final String SITES_ACL = SITES + "j:acl/";
    private static final Set<String> NEVER_MISSING_GROUPS = neverMissingGroups();

    private final JahiaUserManagerService users;
    private final JahiaGroupManagerService groups;
    private final JahiaSitesService sites;
    private final InternalNodes internalNodes;

    OrphanDetector(JahiaUserManagerService users, JahiaGroupManagerService groups, JahiaSitesService sites, InternalNodes internalNodes) {
        this.users = users;
        this.groups = groups;
        this.sites = sites;
        this.internalNodes = internalNodes;
    }

    private static Set<String> neverMissingGroups() {
        final Set<String> names = new HashSet<>(JahiaGroupManagerService.PROTECTED_GROUPS);
        names.addAll(JahiaGroupManagerService.POWERFUL_GROUPS); // adds site-administrators
        return Collections.unmodifiableSet(names);
    }

    // The lookups go through caches that wrap the failures of the repository in runtime exceptions.
    @SuppressWarnings("java:S2221")
    boolean isOrphan(EntryKind kind, JCRNodeWrapper node) {
        try {
            return kind == EntryKind.ACE ? isOrphanAce(node) : isOrphanMember(node);
        } catch (Exception e) {
            logger.error("Cannot check the entry {}, so it is not reported as an orphan", LogText.of(node.getPath()), e);
            return false;
        }
    }

    private boolean isOrphanAce(JCRNodeWrapper ace) throws RepositoryException {
        final String principal = EntryKind.ACE.getReference(ace);
        if (principal == null) {
            return false;
        }
        if (principal.startsWith(USER_PREFIX)) {
            return isMissingUser(principal.substring(USER_PREFIX.length()), siteKeys(ace.getPath()));
        }
        if (principal.startsWith(GROUP_PREFIX)) {
            return isMissingGroup(principal.substring(GROUP_PREFIX.length()), siteKeys(ace.getPath()));
        }
        return false;
    }

    // The lookups are queries, which report an error or a stale index as a missing user: the path is the proof.
    private boolean isMissingUser(String name, Set<String> siteKeys) throws RepositoryException {
        if (JahiaUserManagerService.GUEST_USERNAME.equals(name) || name.equals(users.getRootUserName())
                || users.userExists(name) || siteKeys.stream().anyMatch(siteKey -> users.userExists(name, siteKey))) {
            return false;
        }
        return isMissingPath("/users" + users.getUserSplittingRule().getRelativePathForUsername(name), siteKeys);
    }

    private boolean isMissingGroup(String name, Set<String> siteKeys) throws RepositoryException {
        if (NEVER_MISSING_GROUPS.contains(name)
                || groups.groupExists(null, name) || siteKeys.stream().anyMatch(siteKey -> groups.groupExists(siteKey, name))) {
            return false;
        }
        return isMissingPath("/groups/" + name, siteKeys);
    }

    private boolean isMissingPath(String path, Set<String> siteKeys) throws RepositoryException {
        if (internalNodes.pathExists(path)) {
            return false;
        }
        for (String siteKey : siteKeys) {
            if (internalNodes.pathExists(SITES + siteKey + path)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The sites whose users and groups an access control entry can name, by the rule of the access check
     * (AccessManagerUtils): the site of the content that is read, or systemsite outside the sites. Every site inherits
     * the entries of the root and of /sites, so these can name the users of any site.
     */
    private Set<String> siteKeys(String path) throws RepositoryException {
        if (path.startsWith(ROOT_ACL) || path.startsWith(SITES_ACL)) {
            final Set<String> all = new LinkedHashSet<>(sites.getSitesNames());
            all.add(JahiaSitesService.SYSTEM_SITE_KEY);
            return all;
        }
        return Collections.singleton(path.startsWith(SITES)
                ? StringUtils.substringBefore(path.substring(SITES.length()), "/")
                : JahiaSitesService.SYSTEM_SITE_KEY);
    }

    private boolean isOrphanMember(JCRNodeWrapper member) throws RepositoryException {
        final String target = EntryKind.MEMBER.getReference(member);
        if (target == null || target.isEmpty()) {
            return true; // j:member is mandatory: the node is invalid without it
        }
        try {
            member.getSession().getNodeByIdentifier(target);
            return false;
        } catch (ItemNotFoundException e) {
            // Also thrown when an external provider failed: the session keeps the first error of its providers only
            return !internalNodes.identifierExistsInLive(target);
        }
    }
}
