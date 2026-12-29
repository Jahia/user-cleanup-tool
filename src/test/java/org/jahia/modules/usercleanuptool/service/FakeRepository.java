package org.jahia.modules.usercleanuptool.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.jcr.ItemNotFoundException;
import javax.jcr.PathNotFoundException;
import javax.jcr.RepositoryException;

import org.jahia.services.content.JCRCallback;
import org.jahia.services.content.JCRNodeIteratorWrapper;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.content.JCRWorkspaceWrapper;
import org.jahia.services.content.QueryManagerWrapper;
import org.jahia.services.content.decorator.JCRSiteNode;
import org.jahia.services.query.QueryResultWrapper;
import org.jahia.services.query.QueryWrapper;

/** A small repository of mocks: nodes by identifier, and the two queries of the tool with their limit and offset. */
final class FakeRepository {

    static final String SITE = "mySite";

    final JCRTemplate template = mock(JCRTemplate.class);
    final JCRSessionWrapper session = mock(JCRSessionWrapper.class);
    final JCRSessionWrapper liveSession = mock(JCRSessionWrapper.class);
    private final Map<String, JCRNodeWrapper> nodes = new LinkedHashMap<>();
    private final JCRSiteNode site = mock(JCRSiteNode.class);

    FakeRepository() throws RepositoryException {
        when(site.getSiteKey()).thenReturn(SITE);
        when(template.doExecuteWithSystemSession(any())).thenAnswer(call -> call.<JCRCallback<?>>getArgument(0).doInJCR(session));
        when(session.getNodeByIdentifier(anyString())).thenAnswer(call -> {
            JCRNodeWrapper node = nodes.get(call.<String>getArgument(0));
            if (node == null) {
                throw new ItemNotFoundException(call.<String>getArgument(0));
            }
            return node;
        });
        when(template.doExecuteWithSystemSessionAsUser(isNull(), eq("default"), isNull(), any()))
                .thenAnswer(call -> call.<JCRCallback<?>>getArgument(3).doInJCR(session));
        when(template.doExecuteWithSystemSessionAsUser(isNull(), eq("live"), isNull(), any()))
                .thenAnswer(call -> call.<JCRCallback<?>>getArgument(3).doInJCR(liveSession));
        for (JCRSessionWrapper each : new JCRSessionWrapper[] {session, liveSession}) {
            when(each.getNode(anyString())).thenThrow(new PathNotFoundException());
        }
        when(liveSession.getNodeByIdentifier(anyString())).thenThrow(new ItemNotFoundException());
        QueryManagerWrapper queryManager = mock(QueryManagerWrapper.class);
        JCRWorkspaceWrapper workspace = mock(JCRWorkspaceWrapper.class);
        when(session.getWorkspace()).thenReturn(workspace);
        when(workspace.getQueryManager()).thenReturn(queryManager);
        when(queryManager.createQuery(anyString(), anyString())).thenAnswer(call -> query(call.<String>getArgument(0).contains("[jnt:ace]")));
    }

    private QueryWrapper query(boolean isAceQuery) throws RepositoryException {
        long[] window = {Long.MAX_VALUE, 0};
        QueryWrapper query = mock(QueryWrapper.class);
        doAnswer(call -> window[0] = call.<Long>getArgument(0)).when(query).setLimit(anyLong());
        doAnswer(call -> window[1] = call.<Long>getArgument(0)).when(query).setOffset(anyLong());
        when(query.execute()).thenAnswer(call -> {
            List<JCRNodeWrapper> found = new ArrayList<>();
            for (JCRNodeWrapper node : nodes.values()) {
                if (node == null) {
                    found.add(null);
                } else if (isAceQuery ? node.isNodeType("jnt:ace") : "jnt:member".equals(node.getPrimaryNodeTypeName())) {
                    found.add(node);
                }
            }
            return result(new ArrayList<>(found.stream().skip(window[1]).limit(window[0]).collect(Collectors.toList())));
        });
        return query;
    }

    private static QueryResultWrapper result(List<JCRNodeWrapper> found) throws RepositoryException {
        QueryResultWrapper result = mock(QueryResultWrapper.class);
        when(result.getNodes()).thenAnswer(call -> {
            Iterator<JCRNodeWrapper> iterator = found.iterator();
            JCRNodeIteratorWrapper wrapper = mock(JCRNodeIteratorWrapper.class);
            when(wrapper.getSize()).thenReturn((long) found.size());
            when(wrapper.hasNext()).thenAnswer(next -> iterator.hasNext());
            when(wrapper.nextNode()).thenAnswer(next -> iterator.next());
            return wrapper;
        });
        return result;
    }

    /** Adds an access control entry, for a principal such as {@code u:bob}, or without one when it is null. */
    JCRNodeWrapper ace(String id, String principal) throws RepositoryException {
        JCRNodeWrapper node = node(id, "jnt:ace", "/sites/" + SITE + "/home/j:acl/" + id);
        property(node, "j:principal", principal);
        return node;
    }

    /** Adds a group member that refers to the node of this identifier, or to nothing when it is null. */
    JCRNodeWrapper member(String id, String target) throws RepositoryException {
        JCRNodeWrapper node = node(id, "jnt:member", "/sites/" + SITE + "/groups/editors/j:members/" + id);
        property(node, "j:member", target);
        return node;
    }

    JCRNodeWrapper node(String id, String type, String path) throws RepositoryException {
        JCRNodeWrapper node = mock(JCRNodeWrapper.class);
        when(node.getIdentifier()).thenReturn(id);
        when(node.getName()).thenReturn(id);
        when(node.getPath()).thenReturn(path);
        when(node.getPrimaryNodeTypeName()).thenReturn(type);
        when(node.isNodeType(type)).thenReturn(true);
        when(node.getSession()).thenReturn(session);
        when(node.getResolveSite()).thenReturn(site);
        doAnswer(call -> nodes.remove(id)).when(node).remove();
        nodes.put(id, node);
        return node;
    }

    /** Adds an entry of the search index without node. */
    void addMissingNode(String id) {
        nodes.put(id, null);
    }

    boolean contains(String id) {
        return nodes.containsKey(id);
    }

    static void property(JCRNodeWrapper node, String name, String value) throws RepositoryException {
        when(node.hasProperty(eq(name))).thenReturn(value != null);
        when(node.getPropertyAsString(eq(name))).thenReturn(value);
    }
}
