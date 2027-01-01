/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.pictures;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.eclipse.core.runtime.IStatus;

import com._1c.g5.v8.dt.platform.pictures.zip.IZipPictureContent;
import com._1c.g5.v8.dt.platform.pictures.zip.IZipPictureManifestEntry;
import com._1c.g5.v8.dt.platform.pictures.zip.ZipPictureContentStore;
import com.ditrix.edt.mcp.server.utils.AllowedRoots;
import com.ditrix.edt.mcp.server.utils.SecureXml;

/**
 * A picture file to load into a common picture, read whole and checked by its content before anything is
 * written. The file name decides nothing: the format, and so the stored extension, is what the bytes are.
 *
 * @param extension the extension EDT stores the content under ({@code png}, {@code svg}, {@code zip}, ...)
 * @param bytes the checked content
 * @param description the format and size, for the answer
 */
public record PictureFile(String extension, byte[] bytes, String description)
{
    /** The largest file taken. */
    static final int MAX_BYTES = 10 * 1024 * 1024;

    /** The largest image decoded: a small file can declare a huge one. */
    static final long MAX_PIXELS = 50_000_000L;

    /** The largest unpacked picture set, for the same reason. */
    static final long MAX_UNPACKED_BYTES = 50L * 1024 * 1024;

    private static final int MAX_ENTRIES = 1000;

    private static final String SVG_NAMESPACE = "http://www.w3.org/2000/svg"; //$NON-NLS-1$

    /** The accepted formats, for a refusal. */
    public static final String FORMATS = "PNG, SVG, JPEG, GIF, BMP, ICO or a picture set saved by 1C (Picture.zip)"; //$NON-NLS-1$

    /**
     * Reads and checks the file the caller names inside an Allowed root.
     *
     * @param value the caller's {@code <root>/<path>}
     * @return the checked picture
     * @throws IllegalArgumentException when the location is refused or the file is no usable picture
     */
    public static PictureFile read(String value)
    {
        Path file = AllowedRoots.resolve(value, "content.file").path(); //$NON-NLS-1$
        if (!Files.isRegularFile(file))
        {
            throw new IllegalArgumentException("Picture file not found: " + value + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        byte[] bytes;
        try (InputStream in = Files.newInputStream(file))
        {
            bytes = in.readNBytes(MAX_BYTES + 1);
        }
        catch (IOException e)
        {
            throw new IllegalArgumentException("Cannot read the picture file " + value + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (bytes.length > MAX_BYTES)
        {
            throw new IllegalArgumentException("The picture file " + value + " is larger than " //$NON-NLS-1$ //$NON-NLS-2$
                + MAX_BYTES / (1024 * 1024) + " MB."); //$NON-NLS-1$
        }
        try
        {
            return of(bytes);
        }
        catch (IOException | XMLStreamException | RuntimeException e)
        {
            throw new IllegalArgumentException("The file " + value + " is not a usable picture: " //$NON-NLS-1$ //$NON-NLS-2$
                + e.getMessage() + ". Supply " + FORMATS + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /** Names the format by content and proves that it can be decoded. */
    static PictureFile of(byte[] bytes) throws IOException, XMLStreamException
    {
        if (starts(bytes, 0x89, 'P', 'N', 'G'))
        {
            return raster("png", bytes); //$NON-NLS-1$
        }
        if (starts(bytes, 0xFF, 0xD8, 0xFF))
        {
            return raster("jpg", bytes); //$NON-NLS-1$
        }
        if (starts(bytes, 'G', 'I', 'F', '8'))
        {
            return raster("gif", bytes); //$NON-NLS-1$
        }
        if (starts(bytes, 'B', 'M'))
        {
            return raster("bmp", bytes); //$NON-NLS-1$
        }
        if (starts(bytes, 0, 0, 1, 0))
        {
            return icon(bytes);
        }
        if (starts(bytes, 'P', 'K', 3, 4))
        {
            return pictureSet(bytes);
        }
        if (looksLikeXml(bytes))
        {
            return svg(bytes);
        }
        throw new IOException("its content is of an unknown format"); //$NON-NLS-1$
    }

    private static boolean starts(byte[] bytes, int... signature)
    {
        if (bytes.length < signature.length)
        {
            return false;
        }
        for (int i = 0; i < signature.length; i++)
        {
            if ((bytes[i] & 0xFF) != signature[i])
            {
                return false;
            }
        }
        return true;
    }

    private static PictureFile raster(String extension, byte[] bytes) throws IOException
    {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes)))
        {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext())
            {
                throw new IOException("its " + extension + " content cannot be decoded"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            ImageReader reader = readers.next();
            try
            {
                reader.setInput(in);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long)width * height > MAX_PIXELS)
                {
                    throw new IOException("the image of " + width + "x" + height + " pixels is too large"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                }
                reader.read(0);
                return described(extension, bytes, ", " + width + "x" + height); //$NON-NLS-1$ //$NON-NLS-2$
            }
            finally
            {
                reader.dispose();
            }
        }
    }

    /** An icon file: a directory of images, each of which must lie inside the file. */
    private static PictureFile icon(byte[] bytes) throws IOException
    {
        int count = bytes.length < 6 ? 0 : little(bytes, 4, 2);
        if (count == 0 || bytes.length < 6 + count * 16)
        {
            throw new IOException("its icon directory is empty or cut off"); //$NON-NLS-1$
        }
        for (int i = 0; i < count; i++)
        {
            long size = little(bytes, 6 + i * 16 + 8, 4) & 0xFFFFFFFFL;
            long offset = little(bytes, 6 + i * 16 + 12, 4) & 0xFFFFFFFFL;
            if (size == 0 || offset + size > bytes.length)
            {
                throw new IOException("its icon image " + (i + 1) + " is cut off"); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
        return described("ico", bytes, ", images: " + count); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static int little(byte[] bytes, int at, int length)
    {
        int value = 0;
        for (int i = length - 1; i >= 0; i--)
        {
            value = value << 8 | bytes[at + i] & 0xFF;
        }
        return value;
    }

    /** A picture set is judged by EDT's own reader, once its unpacked size is known to be reasonable. */
    private static PictureFile pictureSet(byte[] bytes) throws IOException
    {
        boolean manifest = false;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes)))
        {
            byte[] buffer = new byte[8192];
            long unpacked = 0;
            int entries = 0;
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry())
            {
                manifest |= IZipPictureContent.MANIFEST_ENTRY_NAME.equals(entry.getName());
                entries++;
                for (int read = zip.read(buffer); read >= 0; read = zip.read(buffer))
                {
                    unpacked += read;
                    if (unpacked > MAX_UNPACKED_BYTES || entries > MAX_ENTRIES)
                    {
                        throw new IOException("the archive is too large when unpacked"); //$NON-NLS-1$
                    }
                }
            }
        }
        if (!manifest)
        {
            throw new IOException("the archive has no " + IZipPictureContent.MANIFEST_ENTRY_NAME //$NON-NLS-1$
                + " and so is not a picture set"); //$NON-NLS-1$
        }
        IStatus status = ZipPictureContentStore.INSTANCE.validate(new ByteArrayInputStream(bytes));
        if (!status.isOK())
        {
            throw new IOException("EDT does not accept the picture set: " + status.getMessage()); //$NON-NLS-1$
        }
        IZipPictureContent content = ZipPictureContentStore.INSTANCE.read(new ByteArrayInputStream(bytes));
        if (content.getPictureEntries().isEmpty())
        {
            throw new IOException("the picture set holds no picture"); //$NON-NLS-1$
        }
        for (IZipPictureManifestEntry entry : content.getPictureEntries())
        {
            checkEntry(content, entry.getName());
        }
        return described("zip", bytes, ", variants: " + content.getPictureEntries().size()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static void checkEntry(IZipPictureContent content, String name) throws IOException
    {
        InputStream in = content.getInputStreamByName(name)
            .orElseThrow(() -> new IOException("the picture set has no file " + name)); //$NON-NLS-1$
        try
        {
            if ("zip".equals(of(in.readAllBytes()).extension())) //$NON-NLS-1$
            {
                throw new IOException("it is an archive"); //$NON-NLS-1$
            }
        }
        catch (IOException | XMLStreamException e)
        {
            throw new IOException("the file " + name + " of the picture set is not a picture: " //$NON-NLS-1$ //$NON-NLS-2$
                + e.getMessage(), e);
        }
    }

    private static boolean looksLikeXml(byte[] bytes)
    {
        String start = new String(bytes, 0, Math.min(bytes.length, 64), StandardCharsets.UTF_8);
        return start.replace("\uFEFF", "").stripLeading().startsWith("<"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static PictureFile svg(byte[] bytes) throws IOException, XMLStreamException
    {
        XMLStreamReader reader = SecureXml.streamFactory().createXMLStreamReader(new ByteArrayInputStream(bytes));
        try
        {
            boolean root = true;
            while (reader.hasNext())
            {
                if (reader.next() == XMLStreamReader.START_ELEMENT && root)
                {
                    root = false;
                    if (!"svg".equals(reader.getLocalName()) || !SVG_NAMESPACE.equals(reader.getNamespaceURI())) //$NON-NLS-1$
                    {
                        throw new IOException("its XML is not an SVG drawing (root element " //$NON-NLS-1$
                            + reader.getLocalName() + ")"); //$NON-NLS-1$
                    }
                }
            }
        }
        finally
        {
            reader.close();
        }
        return described("svg", bytes, ""); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static PictureFile described(String extension, byte[] bytes, String details)
    {
        return new PictureFile(extension, bytes, extension + details + ", " + bytes.length + " bytes"); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
