package org.jahia.modules.usercleanuptool.graphql;

import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.jahia.modules.usercleanuptool.service.DeletionResult;
import org.jahia.modules.usercleanuptool.service.UserCleanupService;
import org.jahia.services.usermanager.JahiaUser;
import org.junit.Before;
import org.junit.Test;

public class UserCleanupMutationTest {

    private UserCleanupService service;
    private UserCleanupMutation mutation;

    @Before
    public void setUp() {
        service = mock(UserCleanupService.class);
        JahiaUser user = mock(JahiaUser.class);
        when(user.getUserKey()).thenReturn("/users/admin");
        mutation = new UserCleanupMutation(service, () -> user);
    }

    @Test
    public void everyFieldRequiresTheAdminPermission() {
        UserCleanupQueryTest.assertAdminOnEveryField(UserCleanupMutation.class, 1);
    }

    @Test
    public void deletesTheChosenEntriesInTheNameOfTheUser() {
        List<String> ids = Arrays.asList("a", "b");
        List<DeletionResult> results = Collections.singletonList(new DeletionResult("a", "/a", DeletionResult.Status.DELETED));
        when(service.delete(ids, "/users/admin")).thenReturn(results);

        assertSame(results, mutation.deleteOrphans(ids));
    }

    @Test
    public void refusesAnEmptyOrTooLargeSelection() {
        UserCleanupQueryTest.assertCode("INVALID_SELECTION", () -> mutation.deleteOrphans(null));
        UserCleanupQueryTest.assertCode("INVALID_SELECTION", () -> mutation.deleteOrphans(Collections.emptyList()));
        UserCleanupQueryTest.assertCode("INVALID_SELECTION", () -> mutation.deleteOrphans(Collections.nCopies(101, "a")));
        verify(service, never()).delete(any(), any());
    }

    @Test
    public void refusesAnIdentifierWithAControlCharacter() {
        for (String id : new String[] {"a\nUser admin deleted", "a\u0000", "a\u0085", "", null}) {
            UserCleanupQueryTest.assertCode("INVALID_SELECTION", () -> mutation.deleteOrphans(Arrays.asList("b", id)));
        }
        verify(service, never()).delete(any(), any());
    }
}
