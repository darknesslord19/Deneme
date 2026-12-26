package app.darknes.designlab;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.provider.MediaStore;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.function.Consumer;

/** Pages drawn in points (72 to the inch), sent to a printer or saved as a PDF. */
final class Print {
    private Print() {}

    static float mm(float v) { return v * 72 / 25.4f; }

    private static PdfDocument pdf(List<Consumer<Canvas>> pages, int w, int h) {
        PdfDocument pdf = new PdfDocument();
        for (int i = 0; i < pages.size(); i++) {
            PdfDocument.Page sheet = pdf.startPage(new PdfDocument.PageInfo.Builder(w, h, i + 1).create());
            pages.get(i).accept(sheet.getCanvas());
            pdf.finishPage(sheet);
        }
        return pdf;
    }

    static void send(Activity a, String name, List<Consumer<Canvas>> pages, int w, int h) {
        PrintManager printers = (PrintManager) a.getSystemService(Context.PRINT_SERVICE);
        PrintDocumentAdapter adapter = new PrintDocumentAdapter() {
            @Override public void onLayout(PrintAttributes old, PrintAttributes now, CancellationSignal stop, LayoutResultCallback done, Bundle extra) {
                if (stop.isCanceled()) { done.onLayoutCancelled(); return; }
                done.onLayoutFinished(new PrintDocumentInfo.Builder(name + ".pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(pages.size()).build(), true);
            }
            @Override public void onWrite(PageRange[] ranges, ParcelFileDescriptor to, CancellationSignal stop, WriteResultCallback done) {
                PdfDocument pdf = pdf(pages, w, h);
                try (OutputStream out = new FileOutputStream(to.getFileDescriptor())) {
                    pdf.writeTo(out);
                    done.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (Exception e) {
                    done.onWriteFailed("Yazılamadı");
                } finally {
                    pdf.close();
                }
            }
        };
        PrintAttributes.MediaSize paper = new PrintAttributes.MediaSize("designlab_" + w + "x" + h, name,
                Math.round(Math.min(w, h) * 1000 / 72f), Math.round(Math.max(w, h) * 1000 / 72f));
        if (w > h) paper = paper.asLandscape();
        try {
            printers.print(name, adapter, new PrintAttributes.Builder().setMediaSize(paper).build());
        } catch (Exception e) {
            ((MainActivity) a).toast("Bu telefonda yazdırma açılamadı. PDF olarak kaydet.");
        }
    }

    static void save(MainActivity a, String name, List<Consumer<Canvas>> pages, int w, int h) {
        Uri uri = null;
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name.replaceAll("[^\\p{L}\\p{N} ._-]", "") + "_" + System.currentTimeMillis() + ".pdf");
            v.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/DesignLab");
            uri = a.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            PdfDocument pdf = pdf(pages, w, h);
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) { pdf.writeTo(out); }
            finally { pdf.close(); }
            a.toast("PDF kaydedildi: İndirilenler/DesignLab");
        } catch (Exception | OutOfMemoryError e) {
            if (uri != null) a.getContentResolver().delete(uri, null, null);
            a.toast("PDF kaydedilemedi");
        }
    }
}
