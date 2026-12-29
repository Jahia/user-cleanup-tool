package org.jahia.modules.usercleanuptool.service;

import javax.jcr.ItemNotFoundException;
import javax.jcr.PathNotFoundException;
import javax.jcr.RepositoryException;
import javax.jcr.UnsupportedRepositoryOperationException;

import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.decorator.JCRSiteNode;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tells whether an entry refers to a user or group that no longer exists. An entry that cannot be checked is
 * never an orphan, because the answer allows its deletion.
 */
class OrphanDetector {

    private static final Logger logger = LoggerFactory.getLogger(OrphanDetector.class);
    private static final String USER_PREFIX = "u:";
    private static final String GROUP_PREFIX = "g:";

    private final JahiaUserManagerService users;
    private final JahiaGroupManagerService groups;

    OrphanDetector(JahiaUserManagerService users, JahiaGroupManagerService groups) {
        this.users = users;
        this.groups = groups;
    }

    // The lookups go through caches that wrap the failures of the repository in runtime exceptions.
    @SuppressWarnings("java:S2221")
    boolean isOrphan(EntryKind kind, JCRNodeWrapper node) {
        try {
            return kind == EntryKind.ACE ? isOrphanAce(node) : isOrphanMember(node);
        } catch (Exception e) {
            logger.error("Cannot check the entry {}, so it is not reported as an orphan", node.getPath(), e);
            return false;
        }
    }

    private boolean isOrphanAce(JCRNodeWrapper ace) throws RepositoryException {
        final String principal = EntryKind.ACE.getReference(ace);
        if (principal == null) {
            return false;
        }
        if (principal.startsWith(USER_PREFIX)) {
            return isMissingUser(principal.substring(USER_PREFIX.length()), siteKey(ace));
        }
        if (principal.startsWith(GROUP_PREFIX)) {
            return isMissingGroup(principal.substring(GROUP_PREFIX.length()), siteKey(ace));
        }
        return false;
    }

    private boolean isMissingUser(String name, String siteKey) {
        return !users.userExists(name)
                && (siteKey == null || !users.userExists(name, siteKey))
                // The user lookup reports a failure of the repository as a missing user. These two always exist.
                && !JahiaUserManagerService.GUEST_USERNAME.equals(name)
                && !name.equals(users.getRootUserName());
    }

    private boolean isMissingGroup(String name, String siteKey) {
        return !JahiaGroupManagerService.PROTECTED_GROUPS.contains(name)
                && !groups.groupExists(null, name)
                && (siteKey == null || !groups.groupExists(siteKey, name));
    }

    private static String siteKey(JCRNodeWrapper node) throws RepositoryException {
        final JCRSiteNode site = node.getResolveSite();
        return site != null ? site.getSiteKey() : null;
    }

    private static boolean isOrphanMember(JCRNodeWrapper member) throws RepositoryException {
        final String target = EntryKind.MEMBER.getReference(member);
        if (target == null || target.isEmpty()) {
            return true; // j:member is mandatory: the node is invalid without it
        }
        try {
            return member.getSession().getNodeByIdentifier(target) == null;
        } catch (ItemNotFoundException e) {
            if (isProviderFailure(e.getCause())) {
                throw e;
            }
            return true;
        }
    }

    /** The session reports the failure of a provider as a missing node, with the failure as its cause. */
    private static boolean isProviderFailure(Throwable cause) {
        return cause instanceof RepositoryException
                && !(cause instanceof ItemNotFoundException)
                && !(cause instanceof PathNotFoundException)
                && !(cause instanceof UnsupportedRepositoryOperationException);
    }
}
