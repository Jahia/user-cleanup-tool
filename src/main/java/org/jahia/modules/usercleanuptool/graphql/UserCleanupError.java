package org.jahia.modules.usercleanuptool.graphql;

import java.util.Collections;

import org.jahia.modules.graphql.provider.dxm.BaseGqlClientException;

import graphql.ErrorType;

/**
 * The reasons for refusing a call. The caller can read them: the {@code code} extension of the error is the name of the
 * constant and is stable, so that the administration page can show the message in the language of the user.
 */
enum UserCleanupError {

    PROVIDER_UNAVAILABLE("An external user or group provider is not available, so its users cannot be told from missing ones"),
    INVALID_PAGE("The offset must be 0 or more, and the limit from 1 to " + UserCleanupQuery.MAX_LIMIT),
    INVALID_SELECTION("Give from 1 to " + UserCleanupMutation.MAX_ENTRIES + " entries to delete, by their identifiers"),
    READ_FAILED("The repository could not be read, see the server log");

    private final String message;

    UserCleanupError(String message) {
        this.message = message;
    }

    BaseGqlClientException toException() {
        return new BaseGqlClientException(message, null, ErrorType.DataFetchingException, Collections.singletonMap("code", name()));
    }
}
