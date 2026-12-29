/** The codes that the server puts in the extensions of its errors (UserCleanupGqlException.Code). */
const ERROR_CODES = ['PROVIDER_UNAVAILABLE', 'INVALID_PAGE', 'INVALID_SELECTION', 'READ_FAILED'];

/** The reasons why the server did not delete an entry (DeletionResult.Status). */
const REFUSALS = ['NOT_FOUND', 'WRONG_TYPE', 'NOT_ORPHAN', 'PROVIDER_UNAVAILABLE', 'FAILED'];

/** The states of an external provider (ExternalProvider.State). */
const STATES = ['AVAILABLE', 'NOT_MOUNTED', 'NOT_AVAILABLE', 'NO_ENTRY', 'CONFIGURATION_WITHOUT_PROVIDER', 'MODULE_STOPPED'];

/** Returns the translation key of the state of a provider. */
export const stateKey = state => `providers.states.${STATES.includes(state) ? state : 'NOT_AVAILABLE'}`;

/** Returns the translation key of a GraphQL error, or the given one when the error has no known code. */
export const errorKey = (error, fallback) => {
    const code = error?.graphQLErrors?.[0]?.extensions?.code;
    return ERROR_CODES.includes(code) ? `error.${code}` : fallback;
};

/** Returns the translation key of the status of an entry that is not deleted. */
export const refusalKey = status => `refusal.${REFUSALS.includes(status) ? status : 'FAILED'}`;

/**
 * Returns the key of the text for one entry or for several. The plural keys of i18next are not used, as the ones that it
 * looks for depend on the JSON format that Jahia sets.
 */
export const countKey = (key, count) => `${key}.${count === 1 ? 'one' : 'other'}`;
