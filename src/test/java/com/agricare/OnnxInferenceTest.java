package com.agricare;

import com.agricare.model.PredictionResult;
import com.agricare.service.DiseaseDetectionService;
import com.agricare.service.ImageProcessingService;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class OnnxInferenceTest {

    private byte[] createSyntheticImage(Color bg, Color fg, boolean drawLeafPattern) throws IOException {
        BufferedImage img = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(bg);
        g.fillRect(0, 0, 300, 300);
        if (drawLeafPattern) {
            g.setColor(fg);
            g.fillOval(55, 35, 190, 230);
            g.setColor(new Color(40, 95, 35));
            g.drawLine(150, 40, 150, 260);
            for (int y = 80; y <= 210; y += 30) {
                g.drawLine(150, y, 90, y - 18);
                g.drawLine(150, y, 210, y - 18);
            }
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void preprocessProducesExpectedNchwTensorShapeAndRange() throws IOException {
        byte[] bytes = createSyntheticImage(new Color(235, 240, 230), new Color(65, 145, 55), true);
        ImageProcessingService svc = new ImageProcessingService();
        ImageProcessingService.ProcessedImage processed = svc.preprocess(bytes);

        float[] tensor = processed.getNchwTensor();
        assertEquals(3 * 224 * 224, tensor.length);
        for (float v : tensor) {
            assertTrue(v >= -1.001f && v <= 1.001f, "Normalized pixel out of [-1, 1]: " + v);
        }
        assertTrue(processed.getColorStdDev() > 10.0);
        assertTrue(processed.getOrganicFoliageRatio() > 0.30);
    }

    @Test
    void onnxModelLoadsAndFlagsBlankImageAsUncertain() throws IOException {
        DiseaseDetectionService service = DiseaseDetectionService.getInstance();
        assertTrue(service.isModelLoaded(), "Expected ONNX model to load from models/: " + service.getModelStatusMessage());
        assertEquals(38, service.getClassCount());

        // Blank uniform blue image should be flagged uncertain
        byte[] blankBlue = createSyntheticImage(new Color(30, 90, 220), new Color(30, 90, 220), false);
        PredictionResult blankResult = service.analyzeLeaf(blankBlue, "Tomato");
        assertTrue(blankResult.isLowConfidence());
        assertEquals("UNCERTAIN", blankResult.getHealthStatus());
        assertFalse(blankResult.isDemoMode());

        // Synthetic leaf image produces valid softmax Top-3 predictions
        byte[] leafBytes = createSyntheticImage(new Color(230, 232, 225), new Color(56, 138, 48), true);
        PredictionResult leafResult = service.analyzeLeaf(leafBytes, "Tomato");
        assertFalse(leafResult.isDemoMode());
        assertEquals(3, leafResult.getTopPredictions().size());
        assertTrue(leafResult.getConfidence() >= 0.0 && leafResult.getConfidence() <= 100.0);
    }
}
