# Manual image fixtures

This directory currently holds 13 owner-supplied JPEG images. Their exact test
scenarios have not been established. No direct source reference was found during
the cleanup, but this does not rule out manual use. Original filenames and bytes
are preserved; `manifest.json` records file sizes and SHA-256 hashes.

Before removing or renaming an image, establish whether it is used for a manual
inspection, model calibration or regression. Add its scenario and expected
observations to the manifest. These files are not generated test reports.
