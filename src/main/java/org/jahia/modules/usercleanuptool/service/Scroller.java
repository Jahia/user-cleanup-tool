package org.jahia.modules.usercleanuptool.service;

import java.util.List;
import java.util.function.Predicate;

import javax.jcr.NodeIterator;
import javax.jcr.RepositoryException;

import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.query.ScrollableQueryCallback;

/** Keeps the nodes of a query that match, after the first ones that match ({@code offset}), up to {@code capacity}. */
class Scroller extends ScrollableQueryCallback<Void> {

    private final Predicate<JCRNodeWrapper> predicate;
    private final List<JCRNodeWrapper> tray;
    private final int capacity;
    private int offset;

    Scroller(Predicate<JCRNodeWrapper> predicate, List<JCRNodeWrapper> tray, int capacity, int offset) {
        this.predicate = predicate;
        this.tray = tray;
        this.capacity = capacity;
        this.offset = offset;
    }

    @Override
    public boolean scroll() throws RepositoryException {
        final NodeIterator nodes = stepResult.getNodes();
        while (nodes.hasNext() && tray.size() < capacity) {
            final JCRNodeWrapper node = (JCRNodeWrapper) nodes.nextNode();
            if (predicate.test(node)) {
                if (offset > 0) {
                    offset--;
                } else {
                    tray.add(node);
                }
            }
        }
        return tray.size() < capacity;
    }

    @Override
    protected Void getResult() {
        return null;
    }
}
