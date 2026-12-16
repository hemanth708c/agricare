package com.agricare.service;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Decodes uploaded leaf images, validates visual integrity, and converts pixels into
 * the exact normalized [1, 3, 224, 224] NCHW float tensor expected by MobileNetV2 ONNX.
 */
public class ImageProcessingService {

    public static final int RESIZE_SHORTEST_EDGE = 256;
    public static final int CROP_SIZE = 224;
    private static final int MIN_IMAGE_DIMENSION = 32;

    static {
        // Ensure ImageIO plugins (including TwelveMonkeys WEBP) are scanned
        ImageIO.scanForPlugins();
    }

    public static final class ProcessedImage {
        private final float[] nchwTensor;
        private final int originalWidth;
        private final int originalHeight;
        private final double colorStdDev;
        private final double organicFoliageRatio;

        public ProcessedImage(float[] nchwTensor, int originalWidth, int originalHeight,
                              double colorStdDev, double organicFoliageRatio) {
            this.nchwTensor = nchwTensor;
            this.originalWidth = originalWidth;
            this.originalHeight = originalHeight;
            this.colorStdDev = colorStdDev;
            this.organicFoliageRatio = organicFoliageRatio;
        }

        public float[] getNchwTensor() {
            return nchwTensor;
        }

        public int getOriginalWidth() {
            return originalWidth;
        }

        public int getOriginalHeight() {
            return originalHeight;
        }

        public double getColorStdDev() {
            return colorStdDev;
        }

        public double getOrganicFoliageRatio() {
            return organicFoliageRatio;
        }
    }

    public ProcessedImage preprocess(byte[] imageBytes) throws IOException {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IllegalArgumentException("Empty image data.");
        }

        BufferedImage source = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (source == null) {
            throw new IllegalArgumentException("Unable to decode image file. The file may be corrupted or unsupported.");
        }

        int origW = source.getWidth();
        int origH = source.getHeight();
        if (origW < MIN_IMAGE_DIMENSION || origH < MIN_IMAGE_DIMENSION) {
            throw new IllegalArgumentException("Image resolution is too small (" + origW + "x" + origH
                    + "). Please upload a clear leaf photograph at least 32x32 pixels.");
        }

        // Convert to opaque RGB image (white background if PNG/WEBP has alpha)
        BufferedImage rgbSource = toOpaqueRgb(source);

        // Step 1: Resize shortest edge to 256 (matching preprocessor_config.json)
        BufferedImage resized = resizeShortestEdge(rgbSource, RESIZE_SHORTEST_EDGE);

        // Step 2: Center-crop to 224x224
        BufferedImage cropped = centerCrop(resized, CROP_SIZE, CROP_SIZE);

        // Step 3: Build NCHW tensor [1, 3, 224, 224] with mean=0.5, std=0.5
        int planeSize = CROP_SIZE * CROP_SIZE;
        float[] tensor = new float[3 * planeSize];

        double sumLuma = 0.0;
        double sumLumaSq = 0.0;
        int organicCount = 0;

        for (int y = 0; y < CROP_SIZE; y++) {
            for (int x = 0; x < CROP_SIZE; x++) {
                int rgb = cropped.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;

                int idx = y * CROP_SIZE + x;
                tensor[idx] = (r / 255.0f - 0.5f) / 0.5f;
                tensor[planeSize + idx] = (g / 255.0f - 0.5f) / 0.5f;
                tensor[2 * planeSize + idx] = (b / 255.0f - 0.5f) / 0.5f;

                double luma = 0.299 * r + 0.587 * g + 0.114 * b;
                sumLuma += luma;
                sumLumaSq += luma * luma;

                if (isOrganicPlantPixel(r, g, b)) {
                    organicCount++;
                }
            }
        }

        double mean = sumLuma / planeSize;
        double variance = Math.max(0.0, (sumLumaSq / planeSize) - (mean * mean));
        double stdDev = Math.sqrt(variance);
        double organicRatio = (double) organicCount / planeSize;

        return new ProcessedImage(tensor, origW, origH, stdDev, organicRatio);
    }

    private BufferedImage toOpaqueRgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_RGB) {
            return src;
        }
        BufferedImage rgb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = rgb.createGraphics();
        g2.setColor(java.awt.Color.WHITE);
        g2.fillRect(0, 0, src.getWidth(), src.getHeight());
        g2.drawImage(src, 0, 0, null);
        g2.dispose();
        return rgb;
    }

    private BufferedImage resizeShortestEdge(BufferedImage src, int targetShort) {
        int w = src.getWidth();
        int h = src.getHeight();
        int newW;
        int newH;
        if (w <= h) {
            newW = targetShort;
            newH = Math.max(targetShort, (int) Math.round((double) h * targetShort / w));
        } else {
            newH = targetShort;
            newW = Math.max(targetShort, (int) Math.round((double) w * targetShort / h));
        }

        BufferedImage resized = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = resized.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.drawImage(src, 0, 0, newW, newH, null);
        g2.dispose();
        return resized;
    }

    private BufferedImage centerCrop(BufferedImage src, int cropW, int cropH) {
        int x = Math.max(0, (src.getWidth() - cropW) / 2);
        int y = Math.max(0, (src.getHeight() - cropH) / 2);
        int w = Math.min(cropW, src.getWidth() - x);
        int h = Math.min(cropH, src.getHeight() - y);

        BufferedImage cropped = new BufferedImage(cropW, cropH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = cropped.createGraphics();
        g2.drawImage(src, 0, 0, cropW, cropH, x, y, x + w, y + h, null);
        g2.dispose();
        return cropped;
    }

    /**
     * Checks whether a pixel exhibits plant-foliage coloration (green, olive, chlorotic yellow,
     * or necrotic tan/brown) to flag completely blank or synthetic non-plant uploads.
     */
    private boolean isOrganicPlantPixel(int r, int g, int b) {
        // Green or yellow-green foliage dominance
        if (g >= b + 8 && g >= 35 && g >= r - 25) {
            return true;
        }
        // Chlorotic yellow / russet / brown lesion tones (warm R >= G > B)
        if (r > b + 18 && g > b + 8 && r >= 45) {
            return true;
        }
        return false;
    }
}
