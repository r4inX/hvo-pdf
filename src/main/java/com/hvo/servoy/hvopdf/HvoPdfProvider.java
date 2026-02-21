package com.hvo.servoy.hvopdf;

import com.servoy.j2db.documentation.ServoyDocumented;
import com.servoy.j2db.scripting.IScriptable;
import com.servoy.j2db.scripting.annotations.JSSignature;
import org.mozilla.javascript.annotations.JSFunction;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.apache.pdfbox.pdmodel.graphics.color.PDOutputIntent;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.cos.COSArray;

import org.apache.xmpbox.XMPMetadata;
import org.apache.xmpbox.schema.DublinCoreSchema;
import org.apache.xmpbox.schema.PDFAIdentificationSchema;
import org.apache.xmpbox.schema.XMPBasicSchema;
import org.apache.xmpbox.xml.XmpSerializer;

import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.NativeObject;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Map;

/**
 * HVO PDF Plugin -- Servoy-Plugin fuer PDF/A-3b Konvertierung und ZUGFeRD E-Rechnungen.
 * <p>
 * Verwendung in Servoy-Scripts:
 * <pre>
 * // PDF zu PDF/A-3b mit eingebetteter ZUGFeRD-XML:
 * var pdfBytes = plugins.hvopdf.convertToPdfA3(sourcePdfBytes, xmlBytes, {
 *     xmlFilename: 'zugferd-invoice.xml',
 *     creator:     'Mein System',
 *     title:       'Rechnung 2024-001'
 * });
 *
 * // PDF/A-Status pruefen:
 * var result = plugins.hvopdf.checkPdfA(pdfBytes);
 * application.output(result);
 * </pre>
 *
 * Verarbeitung erfolgt vollstaendig auf dem Server -- keine Browser-Abhaengigkeiten.
 */
@ServoyDocumented(
    category      = ServoyDocumented.PLUGINS,
    publicName    = "hvopdf",
    scriptingName = "plugins.hvopdf"
)
public class HvoPdfProvider implements IScriptable {

    // =========================================================================
    // 1. convertToPdfA3
    // =========================================================================

    /**
     * Konvertiert eine PDF-Datei in den ISO-Standard PDF/A-3b und bettet optional
     * eine ZUGFeRD- oder Factur-X-XML als assoziierte Datei ein.
     * <p>
     * Die Methode fuehrt folgende Schritte aus:
     * (1) sRGB-OutputIntent hinzufuegen,
     * (2) ISO-konforme PDF/A-3b XMP-Metadaten setzen,
     * (3) XML als Embedded File mit AFRelationship einbetten.
     * <p>
     * Kurzform ohne Optionen – verwendet Standardwerte (Dateiname: zugferd-invoice.xml).
     * Fuer individuelle Einstellungen siehe Ueberladung mit options-Parameter.
     *
     * @sample
     * // Einfache Konvertierung ohne XML:
     * var pdfBytes = plugins.file.readFile('C:/temp/rechnung.pdf');
     * var pdfa3    = plugins.hvopdf.convertToPdfA3(pdfBytes, null);
     * plugins.file.writeFile('C:/temp/rechnung_pdfa3.pdf', pdfa3);
     *
     * // Konvertierung mit ZUGFeRD-XML einbetten:
     * var pdfBytes = plugins.file.readFile('C:/temp/rechnung.pdf');
     * var xmlBytes = plugins.file.readFile('C:/temp/zugferd.xml');
     * var pdfa3    = plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes);
     * plugins.file.writeFile('C:/temp/rechnung_zugferd.pdf', pdfa3);
     *
     * @param pdfBytes Quell-PDF als Byte-Array (z.B. von plugins.file.readFile())
     * @param xmlBytes ZUGFeRD/Factur-X XML als Byte-Array, oder null fuer reine PDF/A-3b Konvertierung ohne Einbettung
     * @return PDF/A-3b-konformes Dokument als Byte-Array mit eingebetteter XML
     */
    @JSFunction
    @JSSignature(returns = byte[].class, arguments = {byte[].class, byte[].class})
    public byte[] js_convertToPdfA3(byte[] pdfBytes, byte[] xmlBytes) throws Exception {
        return js_convertToPdfA3(pdfBytes, xmlBytes, null);
    }

    /**
     * Konvertiert eine PDF-Datei in den ISO-Standard PDF/A-3b und bettet optional
     * eine ZUGFeRD- oder Factur-X-XML als assoziierte Datei ein.
     * <p>
     * Das options-Objekt kann folgende Felder enthalten:
     * <ul>
     *   <li><b>xmlFilename</b> {String} – Dateiname der eingebetteten XML (default: 'zugferd-invoice.xml')</li>
     *   <li><b>creator</b>    {String} – Ersteller-Eintrag im XMP (default: 'HVO PDF Plugin')</li>
     *   <li><b>title</b>      {String} – Dokumenttitel im XMP (default: leer)</li>
     *   <li><b>afRelationship</b> {String} – 'Data' | 'Source' | 'Alternative' | 'Supplement' (default: 'Data')</li>
     * </ul>
     *
     * @sample
     * // Vollstaendige Konvertierung mit allen Optionen:
     * var pdfBytes = plugins.file.readFile('C:/temp/rechnung.pdf');
     * var xmlBytes = plugins.file.readFile('C:/temp/zugferd.xml');
     * var pdfa3 = plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes, {
     *     xmlFilename:    'factur-x.xml',
     *     creator:        'Buchhaltung GmbH',
     *     title:          'Rechnung RE-2026-001',
     *     afRelationship: 'Data'
     * });
     * plugins.file.writeFile('C:/temp/RE-2026-001_zugferd.pdf', pdfa3);
     *
     * // Nachpruefung ob alles eingebettet wurde:
     * var check = JSON.parse(plugins.hvopdf.checkPdfA(pdfa3));
     * application.output('PDF/A-Status: ' + check.label);        // "PDF/A-3B"
     * application.output('Eingebettet:  ' + check.embeddedFiles); // ["factur-x.xml"]
     *
     * @param pdfBytes Quell-PDF als Byte-Array (z.B. von plugins.file.readFile())
     * @param xmlBytes ZUGFeRD/Factur-X XML als Byte-Array, oder null fuer reine Konvertierung
     * @param options  JS-Objekt mit optionalen Konfigurationsparametern (xmlFilename, creator, title, afRelationship), oder null fuer Standardwerte
     * @return PDF/A-3b-konformes Dokument als Byte-Array mit eingebetteter XML
     */
    @JSFunction
    @JSSignature(returns = byte[].class, arguments = {byte[].class, byte[].class, Object.class})
    public byte[] js_convertToPdfA3(byte[] pdfBytes, byte[] xmlBytes, Object options) throws Exception {
        String xmlFilename    = "zugferd-invoice.xml";
        String creator        = "HVO PDF Plugin";
        String title          = "";
        String afRelationship = "Data";

        if (options instanceof NativeObject) {
            NativeObject opts = (NativeObject) options;
            xmlFilename    = getString(opts, "xmlFilename",    xmlFilename);
            creator        = getString(opts, "creator",        creator);
            title          = getString(opts, "title",          title);
            afRelationship = getString(opts, "afRelationship", afRelationship);
        }

        PDDocument doc = Loader.loadPDF(pdfBytes);
        try {
            PDDocumentCatalog catalog = doc.getDocumentCatalog();
            addSrgbOutputIntent(doc, catalog);
            setPdfA3bXmpMetadata(doc, catalog, creator, title);
            if (xmlBytes != null && xmlBytes.length > 0) {
                embedXmlAsAssociatedFile(doc, catalog, xmlBytes, xmlFilename, afRelationship);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } finally {
            doc.close();
        }
    }

    // =========================================================================
    // 2. checkPdfA
    // =========================================================================

    /**
     * Prueft den PDF/A-Konformitaetsstatus einer PDF anhand ihrer XMP-Metadaten
     * und gibt detaillierte Informationen als JSON-String zurueck.
     * <p>
     * <b>Rueckgabe-Felder des JSON-Objekts:</b>
     * <ul>
     *   <li><b>isPdfA</b>        {Boolean}  – true wenn PDF/A-Metadaten vorhanden sind</li>
     *   <li><b>part</b>          {Number}   – PDF/A-Teil (1, 2 oder 3), oder null</li>
     *   <li><b>conformance</b>   {String}   – Konformitaetsstufe ('A', 'B', 'U'), oder null</li>
     *   <li><b>label</b>         {String}   – Lesbare Zusammenfassung, z.B. 'PDF/A-3B' oder 'Kein PDF/A'</li>
     *   <li><b>outputIntents</b> {Number}   – Anzahl der OutputIntents (>0 noetig fuer PDF/A)</li>
     *   <li><b>embeddedFiles</b> {String[]} – Namen aller eingebetteten Dateien</li>
     *   <li><b>pageCount</b>     {Number}   – Seitenanzahl</li>
     *   <li><b>error</b>         {String}   – Fehlermeldung bei Ausnahme, sonst null</li>
     * </ul>
     * <p>
     * Hinweis: Diese Methode prueft nur die Metadaten-Deklaration, keine vollstaendige
     * ISO-19005-Validierung. Fuer vollstaendige Validierung veraPDF verwenden.
     *
     * @sample
     * // Status einer unbekannten PDF pruefen:
     * var pdfBytes = plugins.file.readFile('C:/temp/dokument.pdf');
     * var json     = plugins.hvopdf.checkPdfA(pdfBytes);
     * var info     = JSON.parse(json);
     *
     * if (info.isPdfA) {
     *     application.output('PDF/A-Standard: ' + info.label);           // z.B. "PDF/A-3B"
     *     application.output('OutputIntents:  ' + info.outputIntents);   // z.B. 1
     *     application.output('Eingebettete Dateien: ' + info.embeddedFiles.join(', '));
     * } else {
     *     application.output('Kein PDF/A-Dokument – muss konvertiert werden');
     * }
     *
     * // Nach convertToPdfA3 pruefen:
     * var pdfa3 = plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes);
     * var check = JSON.parse(plugins.hvopdf.checkPdfA(pdfa3));
     * application.output(check.label + ', ' + check.embeddedFiles.length + ' Dateien eingebettet');
     *
     * @param pdfBytes PDF-Dokument als Byte-Array (z.B. von plugins.file.readFile())
     * @return JSON-String mit PDF/A-Status und Dokumentinformationen
     */
    @JSFunction
    public String js_checkPdfA(byte[] pdfBytes) {
        PDDocument doc = null;
        try {
            doc = Loader.loadPDF(pdfBytes);
            PDDocumentCatalog catalog = doc.getDocumentCatalog();

            String pdfaPart = null, pdfaConformance = null;
            PDMetadata meta = catalog.getMetadata();
            if (meta != null) {
                java.io.InputStream xmpStream = meta.exportXMPMetadata();
                String xmp = new String(xmpStream.readAllBytes(), "UTF-8");
                xmpStream.close();
                pdfaPart        = extractXmpValue(xmp, "pdfaid:part");
                pdfaConformance = extractXmpValue(xmp, "pdfaid:conformance");
            }

            int outputIntentCount = catalog.getOutputIntents() != null
                ? catalog.getOutputIntents().size() : 0;

            StringBuilder fileList = new StringBuilder("[");
            PDDocumentNameDictionary names = catalog.getNames();
            if (names != null) {
                PDEmbeddedFilesNameTreeNode efTree = names.getEmbeddedFiles();
                if (efTree != null && efTree.getNames() != null) {
                    boolean first = true;
                    for (String name : efTree.getNames().keySet()) {
                        if (!first) fileList.append(",");
                        fileList.append("\"").append(escapeJson(name)).append("\"");
                        first = false;
                    }
                }
            }
            fileList.append("]");

            boolean isPdfA = pdfaPart != null;
            String label   = isPdfA
                ? "PDF/A-" + pdfaPart + (pdfaConformance != null ? pdfaConformance.toUpperCase() : "")
                : "Kein PDF/A";

            return "{"
                + "\"isPdfA\":"        + isPdfA + ","
                + "\"part\":"          + (pdfaPart != null ? pdfaPart : "null") + ","
                + "\"conformance\":"   + (pdfaConformance != null ? "\"" + escapeJson(pdfaConformance.toUpperCase()) + "\"" : "null") + ","
                + "\"label\":"         + "\"" + escapeJson(label) + "\","
                + "\"outputIntents\":" + outputIntentCount + ","
                + "\"embeddedFiles\":" + fileList + ","
                + "\"pageCount\":"     + doc.getNumberOfPages() + ","
                + "\"error\":null}";

        } catch (Exception e) {
            return "{\"isPdfA\":false,\"part\":null,\"conformance\":null,\"label\":\"Fehler\","
                + "\"outputIntents\":0,\"embeddedFiles\":[],\"pageCount\":0,"
                + "\"error\":\"" + escapeJson(e.getMessage()) + "\"}";
        } finally {
            if (doc != null) try { doc.close(); } catch (IOException ignored) {}
        }
    }

    // =========================================================================
    // 3. getPdfInfo
    // =========================================================================

    /**
     * Liest Dokument-Metadaten und technische Basisinformationen aus einer PDF aus
     * und gibt sie als JSON-String zurueck.
     * <p>
     * <b>Rueckgabe-Felder des JSON-Objekts:</b>
     * <ul>
     *   <li><b>pageCount</b>  {Number} – Seitenanzahl</li>
     *   <li><b>title</b>      {String} – Dokumenttitel (oder null)</li>
     *   <li><b>author</b>     {String} – Autor (oder null)</li>
     *   <li><b>creator</b>    {String} – Erstellende Anwendung (oder null)</li>
     *   <li><b>producer</b>   {String} – PDF-Erzeugerprogramm (oder null)</li>
     *   <li><b>subject</b>    {String} – Betreff (oder null)</li>
     *   <li><b>pdfVersion</b> {String} – PDF-Version, z.B. '1.7'</li>
     *   <li><b>error</b>      {String} – Fehlermeldung bei Ausnahme (nur bei Fehler vorhanden)</li>
     * </ul>
     *
     * @sample
     * // Metadaten einer PDF ausgeben:
     * var pdfBytes = plugins.file.readFile('C:/temp/dokument.pdf');
     * var json     = plugins.hvopdf.getPdfInfo(pdfBytes);
     * var info     = JSON.parse(json);
     *
     * application.output('Seiten:    ' + info.pageCount);
     * application.output('Titel:     ' + info.title);
     * application.output('Autor:     ' + info.author);
     * application.output('Creator:   ' + info.creator);
     * application.output('Producer:  ' + info.producer);
     * application.output('PDF-Ver.:  ' + info.pdfVersion);
     *
     * // In einem Datensatz speichern:
     * foundset.getSelectedRecord().pdf_pagecount = info.pageCount;
     * foundset.getSelectedRecord().pdf_version   = info.pdfVersion;
     *
     * @param pdfBytes PDF-Dokument als Byte-Array (z.B. von plugins.file.readFile())
     * @return JSON-String mit Metadaten (pageCount, title, author, creator, producer, subject, pdfVersion)
     */
    @JSFunction
    public String js_getPdfInfo(byte[] pdfBytes) {
        PDDocument doc = null;
        try {
            doc = Loader.loadPDF(pdfBytes);
            PDDocumentInformation info = doc.getDocumentInformation();
            return "{"
                + "\"pageCount\":"  + doc.getNumberOfPages() + ","
                + "\"title\":"      + jsonStr(info.getTitle())    + ","
                + "\"author\":"     + jsonStr(info.getAuthor())   + ","
                + "\"creator\":"    + jsonStr(info.getCreator())  + ","
                + "\"producer\":"   + jsonStr(info.getProducer()) + ","
                + "\"subject\":"    + jsonStr(info.getSubject())  + ","
                + "\"pdfVersion\":" + jsonStr(String.valueOf(doc.getVersion()))
                + "}";
        } catch (Exception e) {
            return "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}";
        } finally {
            if (doc != null) try { doc.close(); } catch (IOException ignored) {}
        }
    }

    // =========================================================================
    // 4. normalizeLogo
    // =========================================================================

    /**
     * Normalisiert ein Bild (PNG, JPG, GIF, BMP) fuer die sichere Einbettung in PDF/A-3b:
     * Konvertiert auf sRGB-Farbraum und ersetzt Transparenz (Alpha-Kanal) durch
     * einen weissen Hintergrund. Ausgabe ist immer ein RGB-JPEG.
     * <p>
     * <b>Warum noetig:</b> Logos mit Alpha-Kanal (RGBA-PNG) erzeugen in JasperReports
     * und Flying Saucer PDF-SoftMasks, die von PDF/A-Validatoren (veraPDF) als
     * Konformitaetsverstoesse gemeldet werden. Diese Methode entfernt den Alpha-Kanal
     * vor der Berichts-Generierung.
     *
     * @sample
     * // Logo vor JasperReport-Generierung normalisieren:
     * var logoRaw   = plugins.file.readFile('C:/logos/firmenlogo.png');
     * var logoClean = plugins.hvopdf.normalizeLogo(logoRaw);
     * // logoClean als RGB-JPEG in den Report einbinden
     * plugins.file.writeFile('C:/logos/firmenlogo_normalized.jpg', logoClean);
     *
     * // Validation ob Ausgabe ein JPEG ist (Magic Bytes FF D8):
     * var b = new java.io.ByteArrayInputStream(logoClean);
     * application.output('JPEG: ' + (logoClean[0] == -1 && logoClean[1] == -40)); // true
     *
     * @param imageBytes Quellbild als Byte-Array (PNG, JPEG, GIF oder BMP)
     * @return Normalisiertes RGB-JPEG als Byte-Array ohne Transparenz, sicher fuer PDF/A-3b
     */
    @JSFunction
    public byte[] js_normalizeLogo(byte[] imageBytes) throws Exception {
        BufferedImage original = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (original == null) {
            throw new IllegalArgumentException("Bild konnte nicht geladen werden (unbekanntes Format)");
        }
        BufferedImage rgb = new BufferedImage(original.getWidth(), original.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(original, 0, 0, null);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(rgb, "jpg", out);
        return out.toByteArray();
    }

    // =========================================================================
    // 5. mergePdfs
    // =========================================================================

    /**
     * Fuehrt zwei oder mehr PDF-Dokumente in der angegebenen Reihenfolge zu
     * einem einzigen PDF zusammen. Alle Seiten aller Eingabe-PDFs werden
     * in das Ergebnis uebernommen.
     * <p>
     * Das Eingabe-Array muss mindestens 2 Elemente enthalten. Jedes Element
     * muss ein Byte-Array sein (z.B. vom plugins.file.readFile()-Aufruf).
     *
     * @sample
     * // Zwei PDFs zusammenfuehren:
     * var pdf1   = plugins.file.readFile('C:/temp/deckblatt.pdf');
     * var pdf2   = plugins.file.readFile('C:/temp/inhalt.pdf');
     * var merged = plugins.hvopdf.mergePdfs([pdf1, pdf2]);
     * plugins.file.writeFile('C:/temp/gesamt.pdf', merged);
     *
     * // Beliebig viele PDFs zusammenfuehren:
     * var pdfs = [];
     * for (var i = 1; i <= 5; i++) {
     *     pdfs.push(plugins.file.readFile('C:/temp/kapitel_' + i + '.pdf'));
     * }
     * var result = plugins.hvopdf.mergePdfs(pdfs);
     * plugins.file.writeFile('C:/temp/buch.pdf', result);
     *
     * // Seitenzahl nach dem Merge pruefen:
     * var info = JSON.parse(plugins.hvopdf.getPdfInfo(result));
     * application.output('Gesamtseiten: ' + info.pageCount);
     *
     * @param pdfArray JavaScript-Array mit mindestens 2 PDF-Byte-Arrays
     * @return Zusammengefuehrtes PDF als Byte-Array
     */
    @JSFunction
    public byte[] js_mergePdfs(Object pdfArray) throws Exception {
        if (!(pdfArray instanceof NativeArray)) {
            throw new IllegalArgumentException("mergePdfs erwartet ein JavaScript-Array: mergePdfs([pdf1, pdf2])");
        }
        NativeArray arr = (NativeArray) pdfArray;
        if (arr.getLength() < 2) {
            throw new IllegalArgumentException("mergePdfs erwartet mindestens 2 PDFs im Array");
        }
        PDFMergerUtility merger = new PDFMergerUtility();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        merger.setDestinationStream(out);
        for (int i = 0; i < (int) arr.getLength(); i++) {
            Object item = arr.get(i, arr);
            if (!(item instanceof byte[])) {
                throw new IllegalArgumentException("Element [" + i + "] im Array ist kein Byte-Array");
            }
            merger.addSource(new RandomAccessReadBuffer((byte[]) item));
        }
        merger.mergeDocuments(null);
        return out.toByteArray();
    }

    // =========================================================================
    // Private Hilfsmethoden
    // =========================================================================

    private void addSrgbOutputIntent(PDDocument doc, PDDocumentCatalog catalog) throws IOException {
        byte[] iccBytes = ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData();
        PDOutputIntent intent = new PDOutputIntent(doc, new ByteArrayInputStream(iccBytes));
        intent.setInfo("sRGB IEC61966-2.1");
        intent.setOutputCondition("sRGB IEC61966-2.1");
        intent.setOutputConditionIdentifier("sRGB IEC61966-2.1");
        intent.setRegistryName("http://www.color.org");
        catalog.addOutputIntent(intent);
    }

    private void setPdfA3bXmpMetadata(PDDocument doc, PDDocumentCatalog catalog,
                                       String creator, String title) throws Exception {
        XMPMetadata xmp = XMPMetadata.createXMPMetadata();

        PDFAIdentificationSchema pdfaId = xmp.createAndAddPDFAIdentificationSchema();
        pdfaId.setPart(3);
        pdfaId.setConformance("B");

        XMPBasicSchema basic = xmp.createAndAddXMPBasicSchema();
        basic.setCreatorTool(creator);
        basic.setCreateDate(GregorianCalendar.getInstance());
        basic.setModifyDate(GregorianCalendar.getInstance());

        DublinCoreSchema dc = xmp.createAndAddDublinCoreSchema();
        if (title != null && !title.isEmpty()) {
            dc.setTitle("de", title);
        }
        dc.addCreator(creator);

        ByteArrayOutputStream xmpOut = new ByteArrayOutputStream();
        new XmpSerializer().serialize(xmp, xmpOut, true);

        PDMetadata metadata = new PDMetadata(doc);
        metadata.importXMPMetadata(xmpOut.toByteArray());
        catalog.setMetadata(metadata);
    }

    private void embedXmlAsAssociatedFile(PDDocument doc, PDDocumentCatalog catalog,
                                           byte[] xmlBytes, String filename,
                                           String afRelationship) throws IOException {
        PDEmbeddedFile embeddedFile = new PDEmbeddedFile(doc, new ByteArrayInputStream(xmlBytes));
        embeddedFile.setSubtype("application/xml");
        embeddedFile.setSize(xmlBytes.length);
        embeddedFile.setCreationDate(new GregorianCalendar());
        embeddedFile.setModDate(new GregorianCalendar());

        PDComplexFileSpecification fs = new PDComplexFileSpecification();
        fs.setFile(filename);
        fs.setFileUnicode(filename);
        fs.setEmbeddedFile(embeddedFile);
        fs.getCOSObject().setName("AFRelationship", afRelationship);

        Map<String, PDComplexFileSpecification> names = new HashMap<>();
        names.put(filename, fs);
        PDEmbeddedFilesNameTreeNode efTree = new PDEmbeddedFilesNameTreeNode();
        efTree.setNames(names);

        PDDocumentNameDictionary namesDict = new PDDocumentNameDictionary(catalog);
        namesDict.setEmbeddedFiles(efTree);
        catalog.setNames(namesDict);

        COSArray afArray = new COSArray();
        afArray.add(fs.getCOSObject());
        catalog.getCOSObject().setItem("AF", afArray);
    }

    private String getString(NativeObject obj, String key, String defaultValue) {
        Object v = obj.get(key, obj);
        if (v == null || v.toString().equals("undefined") || v.toString().isEmpty()) return defaultValue;
        return v.toString();
    }

    private String extractXmpValue(String xmp, String tag) {
        String open = "<" + tag + ">", close = "</" + tag + ">";
        int start = xmp.indexOf(open);
        if (start < 0) return null;
        int end = xmp.indexOf(close, start);
        if (end < 0) return null;
        return xmp.substring(start + open.length(), end).trim();
    }

    private String jsonStr(String s) {
        return s == null ? "null" : "\"" + escapeJson(s) + "\"";
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
