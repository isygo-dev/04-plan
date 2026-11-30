package eu.isygoit.ui.edyra.aps.views.common;

import eu.isygoit.ui.common.dialog.DialogUploads;

/**
 * Aps entry point to the shared upload limits (see {@link DialogUploads}).
 */
public final class ApsUploads {

    public static final int MAX_FILE_BYTES = DialogUploads.MAX_FILE_BYTES;
    public static final String[] DOCUMENT_MIME_TYPES = DialogUploads.DOCUMENT_MIME_TYPES;

    private ApsUploads() {
    }
}
