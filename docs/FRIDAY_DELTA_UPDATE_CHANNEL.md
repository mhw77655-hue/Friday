# BSDIFF40 delta update channel

The signed release workflow now attempts an exact-base BSDIFF40 patch from the immediately previous published production APK. It validates the base and target metadata, package identity, monotonically increasing version, signing-certificate fingerprint, and both APK SHA-256 digests before generating a patch.

A patch is published only when it is smaller than the target APK. The full signed APK remains available in every release as the recovery path. The installed updater accepts a patch only when the installed version code and exact installed APK SHA-256 match the patch's base metadata. It reconstructs to app-private staging, then checks the target digest, package ID, version name/code and production signer before handing the complete APK to the existing PackageInstaller/Shizuku installer.

The patch is not an Android install package. It is never installed directly and never executed. A patch mismatch, corrupt patch, unsupported algorithm or reconstruction failure discards the patch and falls back to the full APK download. The updater never mutates the installed APK.

## Acceptance boundary

CI unit tests cover BSDIFF40 reconstruction and patch-manifest generation. The exact-size saving is recorded in the release workflow summary; no savings are assumed. Physical acceptance still requires an update from a matching installed base build, successful PackageInstaller completion, and post-update data/identity health verification.

The release workflow also creates a detached SHA-256 signature over the final JSON metadata using the same production private key that signs the APK. The signature asset is verified in CI before upload. The installed updater verifies the metadata signature using the X.509 certificate extracted from the currently installed APK; metadata without a valid signature cannot authorize delta use. Older releases without a signature remain eligible for the full-APK fallback. The reconstructed APK's own Android package signature is independently checked against the installed production signer before installation.
