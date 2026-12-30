package global.deveng.core

/** Writes a small file and shows it in the file manager. Null where the platform has no file manager window. */
internal expect val revealSampleFile: (() -> Boolean)?
