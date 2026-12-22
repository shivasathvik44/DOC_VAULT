package com.vault.feature.document.renderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
interface IPdfRenderer {
    Bundle open(in ParcelFileDescriptor source, String password);
    int[] pageSize(int page);
    ParcelFileDescriptor render(int page, int width, int height, float left, float top, float right, float bottom);
    Bundle isolation();
}
