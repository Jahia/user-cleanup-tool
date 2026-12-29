/** The codes that the server puts in the extensions of its errors (UserCleanupGqlException.Code). */
const ERROR_CODES = ['PROVIDER_UNAVAILABLE', 'INVALID_PAGE', 'INVALID_SELECTION', 'READ_FAILED'];

/** The reasons why the server did not delete an entry (DeletionResult.Status). */
const REFUSALS = ['NOT_FOUND', 'WRONG_TYPE', 'NOT_ORPHAN', 'PROVIDER_UNAVAILABLE', 'FAILED'];

/** Returns the translation key of a GraphQL error, or the given one when the error has no known code. */
export const errorKey = (error, fallback) => {
    const code = error?.graphQLErrors?.[0]?.extensions?.code;
    return ERROR_CODES.includes(code) ? `error.${code}` : fallback;
};

/** Returns the translation key of the status of an entry that is not deleted. */
export const refusalKey = status => `refusal.${REFUSALS.includes(status) ? status : 'FAILED'}`;
