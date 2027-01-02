/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.pictures;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

import org.junit.Test;

/** A loaded picture is judged by its content: every format decodes, and nothing else is let through. */
public class PictureFileTest
{
    private static final String SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"8\" height=\"8\"/>";

    @Test
    public void testRasterFormatIsNamedByContent() throws Exception
    {
        for (String format : new String[] { "png", "jpg", "gif", "bmp" })
        {
            byte[] bytes = image(format);
            PictureFile picture = PictureFile.of(bytes);
            assertEquals(format, picture.extension());
            assertArrayEquals(bytes, picture.bytes());
            assertTrue(picture.description(), picture.description().contains("16x8"));
        }
    }

    @Test
    public void testACutOffRasterIsRefused() throws Exception
    {
        byte[] png = image("png");
        assertThrows(Exception.class, () -> PictureFile.of(Arrays.copyOf(png, 40)));
        assertThrows(Exception.class, () -> PictureFile.of(Arrays.copyOf(png, 6)));
    }

    /** A small file that declares a huge image is refused before it is decoded. */
    @Test
    public void testAHugeDeclaredImageIsRefused() throws Exception
    {
        byte[] png = image("png");
        ByteBuffer header = ByteBuffer.wrap(png);
        header.putInt(16, 16384).putInt(20, 16384);
        CRC32 crc = new CRC32();
        crc.update(png, 12, 17);
        header.putInt(29, (int)crc.getValue());
        IOException e = assertThrows(IOException.class, () -> PictureFile.of(png));
        assertTrue(e.getMessage(), e.getMessage().contains("16384x16384"));
    }

    @Test
    public void testIconImagesMustLieInsideTheFile() throws Exception
    {
        byte[] png = image("png");
        byte[] icon = new byte[22 + png.length];
        icon[2] = 1;
        icon[4] = 1;
        icon[14] = (byte)png.length;
        icon[15] = (byte)(png.length >> 8);
        icon[18] = 22;
        System.arraycopy(png, 0, icon, 22, png.length);
        assertEquals("ico", PictureFile.of(icon).extension());
        assertThrows(IOException.class, () -> PictureFile.of(Arrays.copyOf(icon, icon.length - 1)));
        assertThrows(IOException.class, () -> PictureFile.of(new byte[] { 0, 0, 1, 0, 0, 0 }));
    }

    @Test
    public void testOnlyASvgRootIsASvg() throws Exception
    {
        assertEquals("svg", PictureFile.of(text("<?xml version=\"1.0\"?>\n" + SVG)).extension());
        assertEquals("svg", PictureFile.of(text("\uFEFF" + SVG)).extension());
        assertThrows(IOException.class, () -> PictureFile.of(text("<html><svg/></html>")));
        assertThrows(Exception.class, () -> PictureFile.of(text("<svg xmlns=\"http://www.w3.org/2000/svg\">")));
        assertThrows(IOException.class, () -> PictureFile.of(text("password=1")));
        assertThrows(IOException.class, () -> PictureFile.of(new byte[0]));
    }

    /** An entity that names a local file is never read. */
    @Test
    public void testAnExternalEntityIsRefused()
    {
        assertThrows(Exception.class, () -> PictureFile.of(text("<!DOCTYPE svg [<!ENTITY f SYSTEM \"file:///c:/x\">]>"
            + "<svg xmlns=\"http://www.w3.org/2000/svg\">&f;</svg>")));
    }

    @Test
    public void testAPictureSetNeedsAManifestAndRealPictures() throws Exception
    {
        String manifest = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<Picture>\n"
            + "\t<PictureVariant name=\"a.png\" screenDensity=\"mdpi\"/>\n</Picture>\n";
        PictureFile set = PictureFile.of(zip("manifest.xml", text(manifest), "a.png", image("png")));
        assertEquals("zip", set.extension());
        assertTrue(set.description(), set.description().contains("variants: 1"));

        IOException noManifest = assertThrows(IOException.class, () -> PictureFile.of(zip("a.png", image("png"))));
        assertTrue(noManifest.getMessage(), noManifest.getMessage().contains("manifest.xml"));
        assertThrows(Exception.class, () -> PictureFile.of(zip("manifest.xml", text(manifest))));
        assertThrows(Exception.class,
            () -> PictureFile.of(zip("manifest.xml", text(manifest), "a.png", text("no picture"))));
    }

    @Test
    public void testAnArchiveThatUnpacksTooFarIsRefused() throws Exception
    {
        byte[] bomb = zip("manifest.xml", new byte[(int)PictureFile.MAX_UNPACKED_BYTES + 1]);
        assertTrue(bomb.length < PictureFile.MAX_BYTES);
        IOException e = assertThrows(IOException.class, () -> PictureFile.of(bomb));
        assertTrue(e.getMessage(), e.getMessage().contains("too large"));
    }

    private static byte[] text(String value)
    {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] image(String format) throws IOException
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(format, ImageIO.write(new BufferedImage(16, 8, BufferedImage.TYPE_INT_RGB), format, out));
        return out.toByteArray();
    }

    private static byte[] zip(Object... namesAndBytes) throws IOException
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out))
        {
            for (int i = 0; i < namesAndBytes.length; i += 2)
            {
                zip.putNextEntry(new ZipEntry((String)namesAndBytes[i]));
                zip.write((byte[])namesAndBytes[i + 1]);
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
