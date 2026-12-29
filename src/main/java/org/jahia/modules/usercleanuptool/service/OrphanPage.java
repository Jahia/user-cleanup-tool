package org.jahia.modules.usercleanuptool.service;

import java.util.Collections;
import java.util.List;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

/** One page of a list. The total is not known, because it would need a check of every entry. */
@GraphQLName("UserCleanupPage")
@GraphQLDescription("One page of a list of orphan entries")
public final class OrphanPage {

    private final List<OrphanEntry> entries;
    private final boolean hasMore;

    public OrphanPage(List<OrphanEntry> entries, boolean hasMore) {
        this.entries = Collections.unmodifiableList(entries);
        this.hasMore = hasMore;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("entries")
    @GraphQLDescription("The entries of the page")
    public List<OrphanEntry> getEntries() {
        return entries;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("hasMore")
    @GraphQLDescription("Whether another page follows")
    public boolean hasMore() {
        return hasMore;
    }
}
