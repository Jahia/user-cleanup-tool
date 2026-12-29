package org.jahia.modules.usercleanuptool.service;

import java.util.Arrays;
import java.util.Optional;

import javax.jcr.RepositoryException;

import org.jahia.services.content.JCRNodeWrapper;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLName;

/** The kinds of nodes that the tool lists, and the only ones that it deletes. */
@GraphQLName("UserCleanupEntryKind")
@GraphQLDescription("ACE: an access control entry. MEMBER: a member of a group.")
public enum EntryKind {

    /** An access control entry, which gives roles to a user or to a group. */
    ACE("select * from [jnt:ace]", "j:principal") {
        @Override
        boolean matches(JCRNodeWrapper node) throws RepositoryException {
            return node.isNodeType("jnt:ace");
        }
    },

    /** A member of a group. The exact type only: its subtypes are never listed. */
    MEMBER("select * from [jnt:member] as m where m.['jcr:primaryType'] = 'jnt:member'", "j:member") {
        @Override
        boolean matches(JCRNodeWrapper node) throws RepositoryException {
            return "jnt:member".equals(node.getPrimaryNodeTypeName());
        }
    };

    private final String query;
    private final String referenceProperty;

    EntryKind(String query, String referenceProperty) {
        this.query = query;
        this.referenceProperty = referenceProperty;
    }

    abstract boolean matches(JCRNodeWrapper node) throws RepositoryException;

    String getQuery() {
        return query;
    }

    /** The value that names the user or group: a principal such as {@code u:bob}, or the identifier of a node. */
    String getReference(JCRNodeWrapper node) throws RepositoryException {
        return node.hasProperty(referenceProperty) ? node.getPropertyAsString(referenceProperty) : null;
    }

    static Optional<EntryKind> of(JCRNodeWrapper node) throws RepositoryException {
        for (EntryKind kind : Arrays.asList(values())) {
            if (kind.matches(node)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
