## MODIFIED Requirements

### Requirement: Frontend workspace caches and editor artifacts are ignored by Git
The repository root `.gitignore` SHALL exclude frontend dependency trees (`node_modules/`), compiled static bundles (`dist/`), generated frontend OpenAPI TypeScript definitions (`frontend/src/generated/`), and untracked local IDE metadata (such as `.idea/` and `*.iml`) without hiding committed repository configuration.

#### Scenario: Frontend dependency and bundle directories are ignored
- **GIVEN** untracked directories `frontend/node_modules/` and `frontend/dist/`
- **WHEN** Git evaluates ignore rules against those paths
- **THEN** both directories are reported as ignored

#### Scenario: Generated frontend OpenAPI declarations are ignored
- **GIVEN** an untracked file at `frontend/src/generated/api.d.ts`
- **WHEN** Git evaluates ignore rules against that path
- **THEN** the file is reported as ignored
