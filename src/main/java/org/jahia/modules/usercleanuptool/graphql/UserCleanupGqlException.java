package org.jahia.modules.usercleanuptool.graphql;

import java.util.Collections;

import org.jahia.modules.graphql.provider.dxm.BaseGqlClientException;

import graphql.ErrorType;

/**
 * An error that the caller can read. The {@code code} extension is stable, so that the administration page can show
 * the message in the language of the user.
 */
public class UserCleanupGqlException extends BaseGqlClientException {

    private static final long serialVersionUID = 1L;

    /** The reasons for refusing a call. */
    public enum Code {
        PROVIDER_UNAVAILABLE("An external user or group provider is not available, so its users cannot be told from missing ones"),
        INVALID_PAGE("The offset must be 0 or more, and the limit from 1 to " + UserCleanupQuery.MAX_LIMIT),
        INVALID_SELECTION("Give from 1 to " + UserCleanupMutation.MAX_ENTRIES + " entries to delete, by their identifiers"),
        READ_FAILED("The repository could not be read, see the server log");

        private final String message;

        Code(String message) {
            this.message = message;
        }
    }

    public UserCleanupGqlException(Code code) {
        super(code.message, null, ErrorType.DataFetchingException, Collections.singletonMap("code", code.name()));
    }
}
