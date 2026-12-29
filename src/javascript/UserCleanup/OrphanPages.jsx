import PropTypes from 'prop-types';
import {useTranslation} from 'react-i18next';
import {Button, Typography} from '@jahia/moonstone';
import styles from './UserCleanup.module.scss';

/** The buttons to go through the parts of a list, and how many entries are checked while the end is not reached. */
export const OrphanPages = ({kind, page, nextOffset, isDisabled, onPrevious, onNext}) => {
    const {t} = useTranslation('user-cleanup-tool');
    return (
        <nav aria-label={t(`orphans.${kind}.pages`)} className={styles.uct_pages}>
            {nextOffset !== null && <Typography data-testid={`uct-incomplete-${kind}`}>{t('orphans.incomplete', {checked: nextOffset})}</Typography>}
            <Button
                size="big"
                variant="outlined"
                data-testid={`uct-previous-${kind}`}
                label={t('orphans.previous')}
                isDisabled={page === 1 || isDisabled}
                onClick={onPrevious}
            />
            <Typography>{t('orphans.page', {page})}</Typography>
            <Button
                size="big"
                variant="outlined"
                data-testid={`uct-next-${kind}`}
                label={t('orphans.next')}
                isDisabled={nextOffset === null || isDisabled}
                onClick={onNext}
            />
        </nav>
    );
};

OrphanPages.propTypes = {
    kind: PropTypes.oneOf(['ACE', 'MEMBER']).isRequired,
    page: PropTypes.number.isRequired,
    nextOffset: PropTypes.number,
    isDisabled: PropTypes.bool.isRequired,
    onPrevious: PropTypes.func.isRequired,
    onNext: PropTypes.func.isRequired
};
