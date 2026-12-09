package org.scent.project.data.remote

/**
 * True when the device reached the network but nothing accepted the connection (the server is down or not
 * listening), as opposed to the device having no connection at all. Each engine reports this its own way.
 */
internal expect fun Throwable.isConnectionRefused(): Boolean
