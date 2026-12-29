// @apollo/client without a network. The tests set the answer of useQuery and useMutation.
import {vi} from 'vitest';

export const useQuery = vi.fn();
export const useMutation = vi.fn();
export const gql = strings => strings.join('');
