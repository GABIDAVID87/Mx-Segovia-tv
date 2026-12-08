# media3-extractor-local

This folder contains the AndroidX Media3 1.5.1 extractor module source files copied from the official `androidx/media` tag `1.5.1`.

At this stage the source is UNMODIFIED. It is only the source-module foundation for a later, carefully tested Matroska seek-map change.

Module dependencies are kept on Media3 1.5.1 Maven artifacts for common, container, and decoder. The app must exclude the Maven `media3-extractor` artifact and include this project module to avoid duplicate classes.
