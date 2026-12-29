import PropTypes from 'prop-types';
import {useTranslation} from 'react-i18next';
import {Button, Modal, ModalBody, ModalFooter, ModalHeader, Typography} from '@jahia/moonstone';
import {countKey} from './messageKeys';
import styles from './UserCleanup.module.scss';

/**
 * Confirmation of a deletion. Cancel comes first, because the Modal gives the focus to its first button.
 * Escape and a click outside cancel.
 */
export const ConfirmDialog = ({isOpen, kind, count, onCancel, onConfirm}) => {
    const {t} = useTranslation('user-cleanup-tool');
    const titleId = `uct-confirm-title-${kind}`;
    const bodyId = `uct-confirm-body-${kind}`;
    return (
        <Modal isOpen={isOpen} size="small" aria-labelledby={titleId} aria-describedby={bodyId} onOpenChange={open => !open && onCancel()}>
            <ModalHeader id={titleId} title={t('confirm.title')}/>
            <ModalBody>
                <div id={bodyId}>
                    <Typography>{t(countKey(`confirm.${kind}`, count), {count})}</Typography>
                    <Typography>{t('confirm.providers')}</Typography>
                </div>
            </ModalBody>
            <ModalFooter className={styles.uct_dialogFooter}>
                <Button size="big" variant="outlined" label={t('confirm.cancel')} onClick={onCancel}/>
                <Button size="big" color="danger" data-testid="uct-confirm" label={t(countKey('confirm.delete', count), {count})} onClick={onConfirm}/>
            </ModalFooter>
        </Modal>
    );
};

ConfirmDialog.propTypes = {
    isOpen: PropTypes.bool.isRequired,
    kind: PropTypes.oneOf(['ACE', 'MEMBER']).isRequired,
    count: PropTypes.number.isRequired,
    onCancel: PropTypes.func.isRequired,
    onConfirm: PropTypes.func.isRequired
};
