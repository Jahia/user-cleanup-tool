package org.jahia.modules.usercleanuptool.service;

import java.util.ArrayList;
import java.util.List;

import javax.jcr.RepositoryException;
import javax.jcr.query.Query;

import org.jahia.services.content.JCRNodeIteratorWrapper;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionWrapper;

/** Reads the entries of a kind and keeps the orphans, for a limited number of entries at each call. */
class OrphanScanner {

    private static final int STEP = 100;

    private final OrphanDetector detector;
    private final int maxChecked;

    OrphanScanner(OrphanDetector detector, int maxChecked) {
        this.detector = detector;
        this.maxChecked = maxChecked;
    }

    /**
     * Checks the entries from the given position, until the page is full, the maximum number of entries is checked or
     * no entry is left.
     */
    OrphanPage scan(JCRSessionWrapper session, EntryKind kind, int offset, int limit) throws RepositoryException {
        final Query query = session.getWorkspace().getQueryManager().createQuery(kind.getQuery(), Query.JCR_SQL2);
        final List<OrphanEntry> found = new ArrayList<>();
        final int end = (int) Math.min(Integer.MAX_VALUE, (long) offset + maxChecked);
        int position = offset;
        while (position < end) {
            final int step = Math.min(STEP, end - position);
            final int stepEnd = position + step;
            query.setLimit(step);
            query.setOffset(position);
            final JCRNodeIteratorWrapper nodes = (JCRNodeIteratorWrapper) query.execute().getNodes();
            while (nodes.hasNext()) {
                if (found.size() == limit) {
                    return new OrphanPage(found, position);
                }
                final JCRNodeWrapper node = (JCRNodeWrapper) nodes.nextNode();
                position++;
                // A damaged search index gives null for a node that no longer exists
                if (node != null && detector.isOrphan(kind, node)) {
                    found.add(describe(kind, node));
                }
            }
            if (position < stepEnd) {
                return new OrphanPage(found, null);
            }
        }
        return new OrphanPage(found, position);
    }

    private static OrphanEntry describe(EntryKind kind, JCRNodeWrapper node) throws RepositoryException {
        return new OrphanEntry(node.getIdentifier(), node.getName(), node.getPath(), node.getPrimaryNodeTypeName(), kind.getReference(node));
    }
}
