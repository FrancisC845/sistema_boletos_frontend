package gt.svbgua.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class QRUtil {
    public static void saveQR(String text, int w, int h, File file) throws WriterException, IOException {
        var writer = new QRCodeWriter();
        var matrix = writer.encode(text, BarcodeFormat.QR_CODE, w, h);
        var img = MatrixToImageWriter.toBufferedImage(matrix);
        Files.createDirectories(file.getParentFile().toPath());
        javax.imageio.ImageIO.write(img, "png", file);
    }
}
