/*
 * Root project build script intentionally minimal; module configuration lives in build-logic
 * convention plugins and per-subproject build scripts.
 */
plugins {
    alias(libs.plugins.openapiGenerator) apply false
}
