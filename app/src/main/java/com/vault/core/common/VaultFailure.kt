package com.vault.core.common

/** Only these fixed, non-sensitive descriptions cross the storage/UI boundary. */
enum class FailureCode(val description: String) {
    InvalidPdf(
        "This file does not have a recognizable PDF header. Full PDF validation is not available yet."
    ),
    Unsupported("Choose a PDF document from an accessible document provider."),
    Empty("The selected document is empty."),
    TooLarge("Each PDF must be at most 100 MiB. Select at most 10 files and 300 MiB per batch."),
    AccessLost("Document access was lost. Choose the file again using the system picker."),
    ReadFailed(
        "The provider could not finish reading the document. Try copying it to local Downloads first."
    ),
    LengthMismatch("The provider ended the stream at an unexpected length. Select the file again."),
    NoSpace("There is not enough available device storage for this import."),
    StorageUnavailable("Private storage is unavailable. Existing data has been preserved."),
    MissingKey(
        "An encryption key is missing. Existing data is preserved. Do not clear app data; portable recovery is unavailable."
    ),
    KeyInvalidated(
        "The device invalidated a required key. Existing data is preserved; portable recovery is unavailable."
    ),
    KeyUnavailable(
        "Android Keystore is temporarily unavailable. Existing data is preserved. Reopen Vault after the device is unlocked."
    ),
    InvalidKey("An encryption key is invalid or unavailable. Existing data has been preserved."),
    UnsupportedCrypto(
        "The required encryption operation is unavailable on this device. Import is disabled."
    ),
    Integrity(
        "Document authentication failed. The encrypted file has been preserved; viewing is unavailable."
    ),
    InvalidFormat("This encrypted document uses an unsupported or damaged storage format."),
    InUse("Close the active document before deleting it."),
    Busy("Another import is already active. Complete or cancel it first."),
    InvalidChange("Check the name, collection or wallet order and try again."),
    Cancelled("Import cancelled. No documents from this batch were added."),
}

class VaultFailure(val code: FailureCode) : Exception(code.name)
