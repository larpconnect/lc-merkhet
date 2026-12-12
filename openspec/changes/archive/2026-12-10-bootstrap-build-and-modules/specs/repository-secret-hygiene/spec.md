## ADDED Requirements

### Requirement: Untracked local secrets and key material are ignored by Git
The repository root `.gitignore` SHALL exclude untracked local environment files (`.env` and `.env.*`), PEM certificates or bundles (`*.pem`), private keys (`*.key`), PKCS#12 archives (`*.p12`), and Java keystores (`*.jks`), while keeping `.env.example` unignored so secret-free variable templates remain trackable.

#### Scenario: Local environment and cryptographic files are ignored
- **GIVEN** untracked working-tree files matching `.env`, `.env.local`, `dev-ca.pem`, `client.key`, `keystore.p12`, and `truststore.jks`
- **WHEN** Git evaluates ignore rules against those paths
- **THEN** every one of those paths is reported as ignored

#### Scenario: Secret-free environment template remains trackable
- **GIVEN** a root file named `.env.example`
- **WHEN** Git evaluates ignore rules against `.env.example`
- **THEN** Git does not report `.env.example` as ignored

### Requirement: Frontend workspace caches and editor artifacts are ignored by Git
The repository root `.gitignore` SHALL exclude frontend dependency trees (`node_modules/`), compiled static bundles (`dist/`), and untracked local IDE metadata (such as `.idea/` and `*.iml`) without untrackably hiding committed repository configuration.

#### Scenario: Frontend dependency and bundle directories are ignored
- **GIVEN** untracked directories `frontend/node_modules/` and `frontend/dist/`
- **WHEN** Git evaluates ignore rules against those paths
- **THEN** both directories are reported as ignored
