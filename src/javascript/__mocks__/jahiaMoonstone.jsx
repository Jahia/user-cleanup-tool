// Test doubles for the @jahia/moonstone components of the page, with the markup of the real ones that the tests need.
import {useEffect, useRef} from 'react';
import {createPortal} from 'react-dom';

export const Button = ({label, onClick, isDisabled, size, variant, color, ...rest}) => (
    <button type="button" disabled={isDisabled} data-size={size} data-variant={variant} data-color={color} onClick={onClick} {...rest}>{label}</button>
);

export const Loader = () => <span data-testid="loader"/>;
export const Group = () => <svg data-testid="icon-group"/>;
export const Paper = ({children, ...rest}) => <section {...rest}>{children}</section>;

export const Typography = ({children, component: Component = 'p', variant, weight, ...rest}) => (
    <Component data-variant={variant} {...rest}>{children}</Component>
);

export const LayoutContent = ({header, children, hasPadding, ...rest}) => <div {...rest}>{header}{children}</div>;
export const Header = ({title, mainActions}) => <header><h1>{title}</h1>{mainActions}</header>;

export const Table = ({children, ...rest}) => <table {...rest}>{children}</table>;
export const TableHead = ({children}) => <thead>{children}</thead>;
export const TableBody = ({children}) => <tbody>{children}</tbody>;
export const TableRow = ({children}) => <tr>{children}</tr>;
export const TableHeadCell = ({children, width, ...rest}) => <th {...rest}>{children}</th>;
export const TableBodyCell = ({children, width, ...rest}) => <td {...rest}>{children}</td>;

// As the real Modal, it leaves the page through a portal and hides the rest of the page from assistive technologies.
export const Modal = ({isOpen, onOpenChange, size, children, ...rest}) => {
    const dialog = useRef(null);
    useEffect(() => {
        if (!isOpen) {
            return undefined;
        }

        const outside = [...document.body.children].filter(element => element !== dialog.current);
        outside.forEach(element => element.setAttribute('aria-hidden', 'true'));
        dialog.current.querySelector('button').focus();
        return () => outside.forEach(element => element.removeAttribute('aria-hidden'));
    }, [isOpen]);
    return isOpen && createPortal(
        <div ref={dialog} role="dialog" aria-modal="true" onKeyDown={e => e.key === 'Escape' && onOpenChange(false)} {...rest}>{children}</div>,
        document.body
    );
};

export const ModalHeader = ({title, ...rest}) => <header {...rest}><h4>{title}</h4></header>;
export const ModalBody = ({children}) => <div>{children}</div>;
export const ModalFooter = ({children, ...rest}) => <footer {...rest}>{children}</footer>;
