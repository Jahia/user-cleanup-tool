import {vi} from 'vitest';
import {fireEvent, render, screen} from '@testing-library/react';
import {axe} from 'jest-axe';
import {useMutation, useQuery} from '@apollo/client';
import {UserCleanupAdmin} from '../UserCleanup';
import {GET_PROVIDERS} from '../UserCleanup.gql';

const ldap = isAvailable => ({type: 'USER', key: 'ldap', mountPoint: '/users/providers/ldap', isAvailable});

describe('UserCleanupAdmin', () => {
    let refetch;

    const answerProviders = answer => useQuery.mockImplementation(document => document === GET_PROVIDERS ?
        {loading: false, refetch, ...answer} :
        {loading: false, refetch: vi.fn(), data: {userCleanup: {orphans: {entries: [], hasMore: false}}}});
    const withProviders = (...providers) => answerProviders({data: {userCleanup: {providers}}});

    beforeEach(() => {
        refetch = vi.fn();
        useMutation.mockReturnValue([vi.fn(), {loading: false}]);
    });

    it('shows the providers and both lists, without accessibility violation', async () => {
        withProviders(ldap(true));

        const {container} = render(<UserCleanupAdmin/>);

        expect(screen.getByRole('heading', {level: 1, name: 'title'})).toBeInTheDocument();
        expect(screen.getByRole('table', {name: 'providers.title'})).toHaveTextContent('/users/providers/ldap');
        expect(screen.getByText('providers.available')).toBeInTheDocument();
        expect(screen.getByRole('note')).toHaveTextContent('warning');
        expect(screen.getByTestId('uct-list-ACE')).toBeInTheDocument();
        expect(screen.getByTestId('uct-list-MEMBER')).toBeInTheDocument();
        expect(await axe(container)).toHaveNoViolations();
    });

    it('says that there is no external provider, and still lists', () => {
        withProviders();

        render(<UserCleanupAdmin/>);

        expect(screen.getByTestId('uct-no-provider')).toBeInTheDocument();
        expect(screen.getByTestId('uct-list-ACE')).toBeInTheDocument();
    });

    it('lists nothing while a provider is unavailable, and lets the user check again', () => {
        withProviders(ldap(true), {...ldap(false), type: 'GROUP'});

        render(<UserCleanupAdmin/>);

        expect(screen.getByRole('alert')).toHaveTextContent('blocked');
        expect(screen.getByText('providers.unavailable')).toBeInTheDocument();
        expect(screen.queryByTestId('uct-list-ACE')).not.toBeInTheDocument();
        expect(screen.queryByTestId('uct-list-MEMBER')).not.toBeInTheDocument();
        fireEvent.click(screen.getByRole('button', {name: 'providers.checkAgain'}));
        expect(refetch).toHaveBeenCalledOnce();
    });

    it('lists nothing when the providers cannot be read', () => {
        answerProviders({error: Object.assign(new Error('refused'), {graphQLErrors: [{extensions: {code: 'READ_FAILED'}}]})});

        render(<UserCleanupAdmin/>);

        expect(screen.getByRole('alert')).toHaveTextContent('error.READ_FAILED');
        expect(screen.queryByTestId('uct-list-ACE')).not.toBeInTheDocument();
    });

    it('shows a loader while it reads the providers', () => {
        answerProviders({loading: true});

        render(<UserCleanupAdmin/>);

        expect(screen.getByTestId('loader')).toBeInTheDocument();
        expect(screen.queryByTestId('uct-list-ACE')).not.toBeInTheDocument();
    });

    it('names the page in the browser tab, and restores the title', () => {
        document.title = 'before';
        withProviders();

        const {unmount} = render(<UserCleanupAdmin/>);
        expect(document.title).toContain('title');
        unmount();

        expect(document.title).toBe('before');
    });
});
