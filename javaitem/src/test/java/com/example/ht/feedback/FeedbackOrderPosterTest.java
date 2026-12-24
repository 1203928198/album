package com.example.ht.feedback;

import com.example.ht.service.impl.ImageThumbnailServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import javax.imageio.*;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class FeedbackOrderPosterTest {
    @TempDir Path directory;
    @Test void animatedGifIsServedAsSingleStaticJpegFrameWithoutChangingOriginal() throws Exception {
        Path images=Files.createDirectories(directory.resolve("images"));Path source=images.resolve("animated.gif");ImageWriter gif=ImageIO.getImageWritersByFormatName("gif").next();
        try(ImageOutputStream out=ImageIO.createImageOutputStream(source.toFile())) {
            gif.setOutput(out);gif.prepareWriteSequence(null);
            for(Color color:new Color[]{Color.RED,Color.BLUE}) {BufferedImage frame=new BufferedImage(40,40,BufferedImage.TYPE_INT_RGB);Graphics2D g=frame.createGraphics();g.setColor(color);g.fillRect(0,0,40,40);g.dispose();gif.writeToSequence(new IIOImage(frame,null,null),null);}
            gif.endWriteSequence();
        } finally {gif.dispose();}
        byte[] original=Files.readAllBytes(source);ImageThumbnailServiceImpl service=new ImageThumbnailServiceImpl();ReflectionTestUtils.setField(service,"uploadPath",directory.toString());ResponseEntity<?> response=service.serve("/api/files/thumb/160/images/animated.gif");
        assertEquals(200,response.getStatusCodeValue());assertEquals("image/jpeg",response.getHeaders().getFirst("Content-Type"));Resource resource=(Resource)response.getBody();assertNotNull(resource);
        BufferedImage result=ImageIO.read(resource.getInputStream());assertNotNull(result);Color pixel=new Color(result.getRGB(10,10));assertTrue(pixel.getRed()>200);assertTrue(pixel.getBlue()<50);assertArrayEquals(original,Files.readAllBytes(source));
    }
}
