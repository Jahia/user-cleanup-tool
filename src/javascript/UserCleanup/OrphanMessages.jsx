import PropTypes from 'prop-types';
import {useTranslation} from 'react-i18next';
import {Typography} from '@jahia/moonstone';
import {countKey, errorKey, refusalKey} from './messageKeys';
import styles from './UserCleanup.module.scss';

/** The messages of a list. Both live regions stay on the page, so that assistive technologies announce their changes. */
export const OrphanMessages = ({isLoading, isChecking, results, error, failure}) => {
    const {t} = useTranslation('user-cleanup-tool');
    const deleted = results.filter(({status}) => status === 'DELETED').length;
    const refused = results.filter(({status}) => status !== 'DELETED');
    return (
        <>
            <output aria-live="polite" aria-atomic="true" className={styles.uct_message}>
                {deleted > 0 && <span className={`${styles.uct_alert} ${styles['uct_alert--success']}`}>{t(countKey('result.deleted', deleted), {count: deleted})}</span>}
                {isLoading && <span className={styles.uct_srOnly}>{t('loading')}</span>}
                {isChecking && <Typography component="span">{t('providers.checking')}</Typography>}
            </output>
            <div role="alert" aria-live="assertive" aria-atomic="true" className={styles.uct_message}>
                {error && <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>{t(errorKey(error, 'error.LOAD_FAILED'))}</div>}
                {failure && <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>{t(errorKey(failure, 'error.DELETE_FAILED'))}</div>}
                {refused.length > 0 && (
                    <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>
                        {t(countKey('result.refused', refused.length), {count: refused.length})}
                        <ul className={styles.uct_refusals}>
                            {refused.map(({id, path, status}) => <li key={id}><strong>{path ?? id}</strong> {t(refusalKey(status))}</li>)}
                        </ul>
                    </div>
                )}
            </div>
        </>
    );
};

OrphanMessages.propTypes = {
    isLoading: PropTypes.bool.isRequired,
    isChecking: PropTypes.bool.isRequired,
    results: PropTypes.arrayOf(PropTypes.shape({
        id: PropTypes.string.isRequired,
        path: PropTypes.string,
        status: PropTypes.string.isRequired
    })).isRequired,
    error: PropTypes.object,
    failure: PropTypes.object
};
