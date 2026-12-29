import {useEffect, useRef, useState} from 'react';
import PropTypes from 'prop-types';
import {useMutation, useQuery} from '@apollo/client';
import {useTranslation} from 'react-i18next';
import {Button, Loader, Paper, Typography} from '@jahia/moonstone';
import {DELETE_ORPHANS, GET_ORPHANS} from './UserCleanup.gql';
import {ConfirmDialog} from './ConfirmDialog';
import {OrphanMessages} from './OrphanMessages';
import {OrphanPages} from './OrphanPages';
import {OrphanTable} from './OrphanTable';
import styles from './UserCleanup.module.scss';

const PAGE_SIZE = 25;

/**
 * One kind of orphan entries: its list by pages, the selection, the confirmation and the result of a deletion.
 *
 * It stays on the page while a provider is unavailable (isBlocked), without its entries, to keep the last result.
 * checkProviders reads the state of the external providers again, and resolves to whether all of them are available.
 */
export const OrphanList = ({kind, isBlocked, checkProviders}) => {
    const {t} = useTranslation('user-cleanup-tool');
    // The position of each page up to the current one. The server gives the next one, as it depends on what it checked.
    const [offsets, setOffsets] = useState([0]);
    const [selected, setSelected] = useState([]);
    const [isChecking, setChecking] = useState(false);
    const [isConfirming, setConfirming] = useState(false);
    const [results, setResults] = useState([]);
    const [failure, setFailure] = useState(null);
    const section = useRef(null);

    const {data, loading, error, refetch} = useQuery(GET_ORPHANS, {
        variables: {kind, offset: offsets[offsets.length - 1], limit: PAGE_SIZE},
        skip: isBlocked,
        fetchPolicy: 'network-only',
        notifyOnNetworkStatusChange: true
    });
    const [deleteOrphans, {loading: isDeleting}] = useMutation(DELETE_ORPHANS);

    const orphans = loading || error || isBlocked ? null : data?.userCleanup?.orphans;
    const nextOffset = orphans?.nextOffset;
    const isBusy = isChecking || isDeleting;
    const isWholeListEmpty = orphans?.entries.length === 0 && offsets.length === 1 && nextOffset === null;

    useEffect(() => {
        if (isBlocked) {
            setConfirming(false);
            setSelected([]);
        }
    }, [isBlocked]);

    // The server refuses the list when a provider fails: the list of the providers then shows which one
    useEffect(() => {
        if (error) {
            checkProviders();
        }
    }, [error, checkProviders]);

    const goTo = nextOffsets => {
        setSelected([]);
        setOffsets(nextOffsets);
        checkProviders();
        // The buttons leave the page while the list loads, so the focus would be lost
        section.current?.focus();
    };

    const openConfirmation = async () => {
        if (isChecking) {
            return;
        }

        setChecking(true);
        const isAllowed = await checkProviders();
        setChecking(false);
        setConfirming(isAllowed);
    };

    // The query shows a failure to read the list again
    const reload = () => refetch().catch(err => console.error('The list could not be read again', err));

    const deleteSelected = async () => {
        setConfirming(false);
        setResults([]);
        setFailure(null);
        try {
            const response = await deleteOrphans({variables: {ids: selected}});
            setResults(response.data.userCleanup.deleteOrphans);
        } catch (err) {
            console.error('The deletion failed', err);
            setFailure(err);
        }

        setSelected([]);
        // The button that opened the dialog is now disabled, so the focus would be lost
        section.current?.focus();
        checkProviders();
        reload();
    };

    const titleId = `uct-title-${kind}`;

    return (
        <Paper className={styles.uct_card} data-testid={`uct-list-${kind}`}>
            <div ref={section} tabIndex={-1} role="region" aria-labelledby={titleId} className={styles.uct_section}>
                <Typography component="h2" variant="subheading" weight="bold" id={titleId} className={styles.uct_sectionTitle}>
                    {t(`orphans.${kind}.title`)}
                </Typography>
                <Typography className={styles.uct_description}>{t(`orphans.${kind}.description`)}</Typography>

                <OrphanMessages isLoading={loading} isChecking={isChecking} results={results} error={error} failure={failure}/>

                {loading && <div className={styles.uct_loading}><Loader size="big"/></div>}
                {isBlocked && <Typography>{t('orphans.blocked')}</Typography>}
                {error && !isBlocked && <Button size="big" variant="outlined" label={t('providers.checkAgain')} onClick={reload}/>}
                {isWholeListEmpty && <Typography data-testid={`uct-empty-${kind}`}>{t(`orphans.${kind}.empty`)}</Typography>}
                {orphans?.entries.length === 0 && !isWholeListEmpty && <Typography>{t('orphans.emptyPage')}</Typography>}
                {orphans?.entries.length > 0 && (
                    <OrphanTable
                        kind={kind}
                        entries={orphans.entries}
                        selected={selected}
                        labelledBy={titleId}
                        isDisabled={isBusy}
                        onSelect={setSelected}
                    />
                )}
                {orphans && !isWholeListEmpty && (
                    <div className={styles.uct_actions}>
                        {orphans.entries.length > 0 && (
                            <Button
                                size="big"
                                color="danger"
                                data-testid={`uct-delete-${kind}`}
                                label={t('orphans.delete', {count: selected.length})}
                                isDisabled={selected.length === 0 || isDeleting}
                                onClick={openConfirmation}
                            />
                        )}
                        <OrphanPages
                            kind={kind}
                            page={offsets.length}
                            nextOffset={nextOffset}
                            isDisabled={isBusy}
                            onPrevious={() => goTo(offsets.slice(0, -1))}
                            onNext={() => goTo([...offsets, nextOffset])}
                        />
                    </div>
                )}
            </div>
            <ConfirmDialog isOpen={isConfirming && !isBlocked} kind={kind} count={selected.length} onCancel={() => setConfirming(false)} onConfirm={deleteSelected}/>
        </Paper>
    );
};

OrphanList.propTypes = {
    kind: PropTypes.oneOf(['ACE', 'MEMBER']).isRequired,
    isBlocked: PropTypes.bool.isRequired,
    checkProviders: PropTypes.func.isRequired
};
