import {useEffect} from 'react';
import {useQuery} from '@apollo/client';
import {useTranslation} from 'react-i18next';
import {Button, Header, LayoutContent, Loader, Paper, Typography} from '@jahia/moonstone';
import {GET_PROVIDERS} from './UserCleanup.gql';
import {OrphanList} from './OrphanList';
import {ProvidersTable} from './ProvidersTable';
import {errorKey} from './messageKeys';
import styles from './UserCleanup.module.scss';

const PROVIDERS_TITLE_ID = 'uct-providers-title';

export const UserCleanupAdmin = () => {
    const {t} = useTranslation('user-cleanup-tool');
    const {data, loading, error, refetch} = useQuery(GET_PROVIDERS, {fetchPolicy: 'network-only', notifyOnNetworkStatusChange: true});

    useEffect(() => {
        const previousTitle = document.title;
        document.title = `${t('title')} — Jahia Administration`;
        return () => {
            document.title = previousTitle;
        };
    }, [t]);

    const providers = data?.userCleanup?.providers;
    const isBlocked = Boolean(providers?.some(({isAvailable}) => !isAvailable));

    return (
        <LayoutContent hasPadding className={styles.uct_layout} header={<Header title={t('title')}/>}>
            <div role="alert" aria-live="assertive" aria-atomic="true" className={styles.uct_message}>
                {error && <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>{t(errorKey(error, 'error.LOAD_FAILED'))}</div>}
                {isBlocked && (
                    <div data-testid="uct-blocked" className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>
                        <strong>{t('blockedTitle')}</strong> {t('blocked')}
                    </div>
                )}
            </div>

            <Paper className={styles.uct_card}>
                <Typography className={styles.uct_description}>{t('description')}</Typography>
                <Typography component="h2" variant="subheading" weight="bold" id={PROVIDERS_TITLE_ID} className={styles.uct_sectionTitle}>
                    {t('providers.title')}
                </Typography>
                <div role="note" className={`${styles.uct_alert} ${styles['uct_alert--warning']}`}>
                    <strong>{t('warningTitle')}</strong> {t('warning')}
                </div>
                {loading && (
                    <div className={styles.uct_loading} role="status">
                        <span className={styles.uct_srOnly}>{t('loading')}</span>
                        <Loader size="big"/>
                    </div>
                )}
                {providers?.length === 0 && <Typography data-testid="uct-no-provider">{t('providers.none')}</Typography>}
                {providers?.length > 0 && <ProvidersTable providers={providers} labelledBy={PROVIDERS_TITLE_ID}/>}
                {(isBlocked || error) && (
                    <div className={styles.uct_actions}>
                        <Button size="big" variant="outlined" data-testid="uct-check-again" label={t('providers.checkAgain')} isDisabled={loading} onClick={() => refetch()}/>
                    </div>
                )}
            </Paper>

            {providers && !isBlocked && (
                <>
                    <OrphanList kind="ACE"/>
                    <OrphanList kind="MEMBER"/>
                </>
            )}
        </LayoutContent>
    );
};
