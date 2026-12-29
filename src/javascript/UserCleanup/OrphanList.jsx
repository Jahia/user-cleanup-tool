import {useEffect, useRef, useState} from 'react';
import PropTypes from 'prop-types';
import {useMutation, useQuery} from '@apollo/client';
import {useTranslation} from 'react-i18next';
import {Button, Loader, Paper, Typography} from '@jahia/moonstone';
import {DELETE_ORPHANS, GET_ORPHANS} from './UserCleanup.gql';
import {ConfirmDialog} from './ConfirmDialog';
import {OrphanTable} from './OrphanTable';
import {errorKey, refusalKey} from './messageKeys';
import styles from './UserCleanup.module.scss';

export const PAGE_SIZE = 25;

/** One kind of orphan entries: its list by pages, the selection, the confirmation and the result of a deletion. */
export const OrphanList = ({kind}) => {
    const {t} = useTranslation('user-cleanup-tool');
    const [page, setPage] = useState(0);
    const [selected, setSelected] = useState([]);
    const [isConfirming, setConfirming] = useState(false);
    const [results, setResults] = useState(null);
    const [failure, setFailure] = useState(null);
    const section = useRef(null);

    const {data, loading, error, refetch} = useQuery(GET_ORPHANS, {
        variables: {kind, offset: page * PAGE_SIZE, limit: PAGE_SIZE},
        fetchPolicy: 'network-only',
        notifyOnNetworkStatusChange: true
    });
    const [deleteOrphans, {loading: isDeleting}] = useMutation(DELETE_ORPHANS);

    const orphans = loading || error ? null : data?.userCleanup?.orphans;
    const isPastTheEnd = orphans?.entries.length === 0 && page > 0;

    // The deletion of every entry of the last page leaves that page empty
    useEffect(() => {
        if (isPastTheEnd) {
            setPage(current => current - 1);
        }
    }, [isPastTheEnd]);

    const goTo = nextPage => {
        setSelected([]);
        setPage(nextPage);
    };

    const deleteSelected = async () => {
        setConfirming(false);
        setResults(null);
        setFailure(null);
        try {
            const response = await deleteOrphans({variables: {ids: selected}});
            setResults(response.data.userCleanup.deleteOrphans);
        } catch (err) {
            console.error('The deletion failed', err);
            setFailure(t(errorKey(err, 'error.DELETE_FAILED')));
        }

        setSelected([]);
        // The button that opened the dialog is now disabled, so the focus would be lost
        section.current?.focus();
        // A failure to read the list again is shown by the query
        refetch().catch(err => console.error('The list could not be read again', err));
    };

    const titleId = `uct-title-${kind}`;
    const deleted = results?.filter(({status}) => status === 'DELETED').length ?? 0;
    const refused = results?.filter(({status}) => status !== 'DELETED') ?? [];

    return (
        <Paper className={styles.uct_card} data-testid={`uct-list-${kind}`}>
            <div ref={section} tabIndex={-1} role="region" aria-labelledby={titleId} className={styles.uct_section}>
                <Typography component="h2" variant="subheading" weight="bold" id={titleId} className={styles.uct_sectionTitle}>
                    {t(`orphans.${kind}.title`)}
                </Typography>
                <Typography className={styles.uct_description}>{t(`orphans.${kind}.description`)}</Typography>

                <div role="status" aria-live="polite" aria-atomic="true" className={styles.uct_message}>
                    {deleted > 0 && <div className={`${styles.uct_alert} ${styles['uct_alert--success']}`}>{t('result.deleted', {count: deleted})}</div>}
                    {loading && <span className={styles.uct_srOnly}>{t('loading')}</span>}
                </div>
                <div role="alert" aria-live="assertive" aria-atomic="true" className={styles.uct_message}>
                    {error && <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>{t(errorKey(error, 'error.LOAD_FAILED'))}</div>}
                    {failure && <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>{failure}</div>}
                    {refused.length > 0 && (
                        <div className={`${styles.uct_alert} ${styles['uct_alert--error']}`}>
                            {t('result.refused', {count: refused.length})}
                            <ul className={styles.uct_refusals}>
                                {refused.map(({id, path, status}) => <li key={id}><strong>{path ?? id}</strong> {t(refusalKey(status))}</li>)}
                            </ul>
                        </div>
                    )}
                </div>

                {loading && <div className={styles.uct_loading}><Loader size="big"/></div>}
                {orphans?.entries.length === 0 && !isPastTheEnd && <Typography data-testid={`uct-empty-${kind}`}>{t(`orphans.${kind}.empty`)}</Typography>}
                {orphans?.entries.length > 0 && (
                    <>
                        <OrphanTable
                            kind={kind}
                            entries={orphans.entries}
                            selected={selected}
                            labelledBy={titleId}
                            isDisabled={isDeleting}
                            onSelect={setSelected}
                        />
                        <div className={styles.uct_actions}>
                            <Button
                                size="big"
                                color="danger"
                                data-testid={`uct-delete-${kind}`}
                                label={t('orphans.delete', {count: selected.length})}
                                isDisabled={selected.length === 0 || isDeleting}
                                onClick={() => setConfirming(true)}
                            />
                            <nav aria-label={t(`orphans.${kind}.pages`)} className={styles.uct_pages}>
                                <Button
                                    size="big"
                                    variant="outlined"
                                    data-testid={`uct-previous-${kind}`}
                                    label={t('orphans.previous')}
                                    isDisabled={page === 0 || isDeleting}
                                    onClick={() => goTo(page - 1)}
                                />
                                <Typography>{t('orphans.page', {page: page + 1})}</Typography>
                                <Button
                                    size="big"
                                    variant="outlined"
                                    data-testid={`uct-next-${kind}`}
                                    label={t('orphans.next')}
                                    isDisabled={!orphans.hasMore || isDeleting}
                                    onClick={() => goTo(page + 1)}
                                />
                            </nav>
                        </div>
                    </>
                )}
            </div>
            <ConfirmDialog isOpen={isConfirming} kind={kind} count={selected.length} onCancel={() => setConfirming(false)} onConfirm={deleteSelected}/>
        </Paper>
    );
};

OrphanList.propTypes = {
    kind: PropTypes.oneOf(['ACE', 'MEMBER']).isRequired
};
