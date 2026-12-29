package org.jahia.modules.usercleanuptool.service;

import java.util.Collections;
import java.util.List;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

/** One page of a list. The number of orphans is not known, because it would need a check of every entry. */
@GraphQLName("UserCleanupPage")
@GraphQLDescription("One page of a list of orphan entries")
public final class OrphanPage {

    private final List<OrphanEntry> entries;
    private final Integer nextOffset;

    public OrphanPage(List<OrphanEntry> entries, Integer nextOffset) {
        this.entries = Collections.unmodifiableList(entries);
        this.nextOffset = nextOffset;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("entries")
    @GraphQLDescription("The entries of the page")
    public List<OrphanEntry> getEntries() {
        return entries;
    }

    /** The server checks a limited number of entries for each call, so a page can be short, or empty, before the end. */
    @GraphQLField
    @GraphQLName("nextOffset")
    @GraphQLDescription("Number of entries checked so far, to give as the offset of the next page. Null when every entry was checked.")
    public Integer getNextOffset() {
        return nextOffset;
    }
}
