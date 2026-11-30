package eu.isygoit.ui.plan.workforce.views.common;

import eu.isygoit.ui.common.dialog.DialogUploads;

/**
 * Workforce entry point to the shared upload limits (see {@link DialogUploads}).
 */
public final class WorkforceUploads {

    public static final int MAX_FILE_BYTES = DialogUploads.MAX_FILE_BYTES;
    public static final String[] DOCUMENT_MIME_TYPES = DialogUploads.DOCUMENT_MIME_TYPES;

    private WorkforceUploads() {
    }
}
