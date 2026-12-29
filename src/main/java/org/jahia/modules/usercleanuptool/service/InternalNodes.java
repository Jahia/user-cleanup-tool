package org.jahia.modules.usercleanuptool.service;

import javax.jcr.ItemNotFoundException;
import javax.jcr.PathNotFoundException;
import javax.jcr.RepositoryException;

import org.jahia.api.Constants;
import org.jahia.services.content.JCRTemplate;

/**
 * Reads nodes directly, without the search index and without the caches of the user and group lookups. Only the answer
 * "not found" means that a node is missing: every other error is thrown.
 */
class InternalNodes {

    private static final String[] WORKSPACES = {Constants.EDIT_WORKSPACE, Constants.LIVE_WORKSPACE};

    private final JCRTemplate template;

    InternalNodes(JCRTemplate template) {
        this.template = template;
    }

    boolean pathExists(String path) throws RepositoryException {
        for (String workspace : WORKSPACES) {
            if (pathExists(path, workspace)) {
                return true;
            }
        }
        return false;
    }

    private boolean pathExists(String path, String workspace) throws RepositoryException {
        return template.doExecuteWithSystemSessionAsUser(null, workspace, null, session -> {
            try {
                session.getNode(path);
                return true;
            } catch (PathNotFoundException e) {
                return false;
            }
        });
    }

    boolean identifierExistsInLive(String id) throws RepositoryException {
        return template.doExecuteWithSystemSessionAsUser(null, Constants.LIVE_WORKSPACE, null, session -> {
            try {
                session.getNodeByIdentifier(id);
                return true;
            } catch (ItemNotFoundException e) {
                return false;
            }
        });
    }
}
