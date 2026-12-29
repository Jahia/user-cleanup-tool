package org.jahia.modules.usercleanuptool.graphql;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import javax.jcr.RepositoryException;

import org.jahia.modules.graphql.provider.dxm.BaseGqlClientException;
import org.jahia.modules.graphql.provider.dxm.security.GraphQLRequiresPermission;
import org.jahia.modules.usercleanuptool.service.EntryKind;
import org.jahia.modules.usercleanuptool.service.OrphanPage;
import org.jahia.modules.usercleanuptool.service.ProviderUnavailableException;
import org.jahia.modules.usercleanuptool.service.UserCleanupService;
import org.junit.Before;
import org.junit.Test;
import org.junit.function.ThrowingRunnable;

import graphql.annotations.annotationTypes.GraphQLField;

public class UserCleanupQueryTest {

    private UserCleanupService service;
    private UserCleanupQuery query;

    @Before
    public void setUp() {
        service = mock(UserCleanupService.class);
        query = new UserCleanupQuery(service);
    }

    static void assertCode(String code, ThrowingRunnable call) {
        assertEquals(code, assertThrows(BaseGqlClientException.class, call).getExtensions().get("code"));
    }

    static void assertAdminOnEveryField(Class<?> type, int expectedFields) {
        List<Method> fields = Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(GraphQLField.class))
                .collect(Collectors.toList());
        assertEquals(expectedFields, fields.size());
        for (Method field : fields) {
            GraphQLRequiresPermission permission = field.getAnnotation(GraphQLRequiresPermission.class);
            assertNotNull(field.getName() + " declares no permission", permission);
            assertEquals("admin", permission.value());
        }
    }

    @Test
    public void everyFieldRequiresTheAdminPermission() {
        assertAdminOnEveryField(UserCleanupQuery.class, 2);
    }

    @Test
    public void readsTheFirst25OrphansByDefault() throws Exception {
        OrphanPage page = new OrphanPage(Collections.emptyList(), null);
        when(service.getOrphans(EntryKind.ACE, 0, 25)).thenReturn(page);

        assertSame(page, query.getOrphans(EntryKind.ACE, null, null));
    }

    @Test
    public void readsTheRequestedPage() throws Exception {
        query.getOrphans(EntryKind.MEMBER, 200, 100);

        verify(service).getOrphans(EntryKind.MEMBER, 200, 100);
    }

    @Test
    public void refusesAnInvalidPage() throws Exception {
        assertCode("INVALID_PAGE", () -> query.getOrphans(EntryKind.ACE, -1, 25));
        assertCode("INVALID_PAGE", () -> query.getOrphans(EntryKind.ACE, 0, 0));
        assertCode("INVALID_PAGE", () -> query.getOrphans(EntryKind.ACE, 0, 101));
        verify(service, never()).getOrphans(any(), anyInt(), anyInt());
    }

    @Test
    public void saysThatAProviderIsNotAvailable() throws Exception {
        when(service.getOrphans(EntryKind.ACE, 0, 25)).thenThrow(new ProviderUnavailableException());

        assertCode("PROVIDER_UNAVAILABLE", () -> query.getOrphans(EntryKind.ACE, 0, 25));
    }

    @Test
    public void reportsAFailureOfTheRepository() throws Exception {
        when(service.getOrphans(EntryKind.ACE, 0, 25)).thenThrow(new RepositoryException("internal detail"));
        when(service.getProviders()).thenThrow(new RepositoryException("internal detail"));

        assertCode("READ_FAILED", () -> query.getOrphans(EntryKind.ACE, 0, 25));
        assertCode("READ_FAILED", () -> query.getProviders());
    }

    @Test
    public void reportsAConfigurationThatCannotBeRead() throws Exception {
        when(service.getProviders()).thenThrow(new IllegalStateException("internal detail"));

        assertCode("READ_FAILED", () -> query.getProviders());
    }
}
