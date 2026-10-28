/** @type {import('jest').Config} */
module.exports = {
  testEnvironment: 'jsdom',
  roots: ['<rootDir>/src'],
  transform: {
    '^.+\\.tsx?$': ['ts-jest', { tsconfig: '<rootDir>/tsconfig.jest.json' }],
  },
  moduleNameMapper: {
    '\\.(css)$': 'identity-obj-proxy',
    // axios ships ESM by default; point Jest at its CommonJS build.
    '^axios$': 'axios/dist/node/axios.cjs',
  },
  setupFilesAfterEnv: ['<rootDir>/src/setupTests.ts'],
};
