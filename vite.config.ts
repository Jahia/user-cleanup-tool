/// <reference types="vitest/config" />
import {fileURLToPath} from 'node:url';
import {defineConfig} from 'vite';
import jahiaFederationPlugin from '@jahia/vite-federation-plugin';
import sbom from 'rollup-plugin-sbom';

// Vitest reuses this file: the federation plugin rewrites the shared imports for the
// app-shell runtime, so it is only used for the production build.
const isVitest = Boolean(process.env.VITEST);
const mock = name => fileURLToPath(new URL(`./src/javascript/__mocks__/${name}`, import.meta.url));

export default defineConfig({
    build: {
        outDir: 'src/main/resources/javascript/apps'
    },
    plugins: isVitest ? [] : [
        jahiaFederationPlugin({
            exposes: {
                './init': './src/javascript/init.js'
            }
        }),
        sbom({specVersion: '1.4', rootComponentType: 'library', outDir: 'bom'})
    ],
    test: {
        globals: true,
        environment: 'jsdom',
        include: ['src/javascript/**/__tests__/**/*.test.{js,jsx}'],
        setupFiles: ['./src/javascript/__mocks__/setupTests.js'],
        // The Jahia and third-party modules that are not available under jsdom
        alias: [
            {find: /^@jahia\/moonstone$/, replacement: mock('jahiaMoonstone.jsx')},
            {find: /^react-i18next$/, replacement: mock('reactI18next.jsx')},
            {find: /^@apollo\/client$/, replacement: mock('apolloClient.jsx')},
            {find: /^@jahia\/ui-extender$/, replacement: mock('uiExtender.js')}
        ],
        // CSS Modules keep their class names, so that styles.foo === 'foo'
        css: {
            include: [/\.module\.scss$/],
            modules: {classNameStrategy: 'non-scoped'}
        },
        coverage: {
            provider: 'v8',
            include: ['src/javascript/**/*.{js,jsx}'],
            exclude: ['src/javascript/__mocks__/**', 'src/javascript/**/__tests__/**', 'src/javascript/init.js'],
            reporter: ['text', 'lcov', 'clover', 'json']
        }
    }
});
