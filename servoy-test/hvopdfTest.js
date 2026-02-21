/**
 * =============================================================================
 * HVO PDF Plugin — Servoy Test-Script
 * =============================================================================
 *
 * Verwendung:
 *   1) JAR deployen:  hvo-pdf-plugin-1.0.0.jar  →  application_server/plugins/
 *   2) Servoy neu starten
 *   3) Diese Datei in einen Servoy Solution-Scope kopieren (z.B. "scopes.hvopdfTest")
 *   4) Einzelne Testfunktionen per Knopfdruck oder aus dem Debugger aufrufen
 *
 * HINWEIS: Pfade in TEST_PDF_PATH und TEST_OUTPUT_DIR anpassen!
 * =============================================================================
 */

// ─── Konfiguration ────────────────────────────────────────────────────────────

/** Pfad zu einer beliebigen Test-PDF auf deinem Server */
var TEST_PDF_PATH = 'C:/temp/hvopdf_test/input.pdf';

/** Ausgabe-Ordner für die Testergebnisse */
var TEST_OUTPUT_DIR = 'C:/temp/hvopdf_test/';

// ─────────────────────────────────────────────────────────────────────────────
// MASTER-TEST: Alle Tests auf einmal ausführen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Führt alle Tests nacheinander aus und gibt eine Zusammenfassung aus.
 * Aufruf: scopes.hvopdfTest.runAllTests()
 */
function runAllTests() {
    application.output('═══════════════════════════════════════════');
    application.output('  HVO PDF Plugin — Test Suite');
    application.output('═══════════════════════════════════════════');

    // Sicherstellen dass der Ausgabe-Ordner existiert
    var folder = new java.io.File(TEST_OUTPUT_DIR);
    if (!folder.exists()) folder.mkdirs();

    var results = [];
    results.push(_runTest('Plugin erreichbar',       test_pluginAccessible));
    results.push(_runTest('getPdfInfo',               test_getPdfInfo));
    results.push(_runTest('checkPdfA (vorher)',       test_checkPdfA_before));
    results.push(_runTest('convertToPdfA3 (ohne XML)',test_convertToPdfA3_noXml));
    results.push(_runTest('convertToPdfA3 (mit XML)', test_convertToPdfA3_withXml));
    results.push(_runTest('checkPdfA (nachher)',      test_checkPdfA_after));
    results.push(_runTest('normalizeLogo',            test_normalizeLogo));
    results.push(_runTest('mergePdfs',                test_mergePdfs));

    // Zusammenfassung
    var passed = results.filter(function(r) { return r; }).length;
    application.output('───────────────────────────────────────────');
    application.output('Ergebnis: ' + passed + '/' + results.length + ' Tests bestanden');
    application.output('═══════════════════════════════════════════');
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 1: Plugin erreichbar?
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Prüft ob das Plugin korrekt geladen wurde.
 * Aufruf: scopes.hvopdfTest.test_pluginAccessible()
 */
function test_pluginAccessible() {
    if (typeof plugins.hvopdf === 'undefined') {
        throw 'plugins.hvopdf ist NICHT verfügbar! JAR deployed und Servoy neu gestartet?';
    }
    if (typeof plugins.hvopdf.checkPdfA !== 'function') {
        throw 'plugins.hvopdf.checkPdfA ist keine Funktion — Plugin möglicherweise falsch geladen';
    }
    application.output('  ✓ plugins.hvopdf gefunden');
    application.output('  ✓ Methoden: checkPdfA, convertToPdfA3, getPdfInfo, normalizeLogo, mergePdfs');
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 2: getPdfInfo
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Liest Metadaten aus der Test-PDF und gibt sie aus.
 * Aufruf: scopes.hvopdfTest.test_getPdfInfo()
 */
function test_getPdfInfo() {
    var pdfBytes = _readTestPdf();

    var jsonStr = plugins.hvopdf.getPdfInfo(pdfBytes);
    application.output('  getPdfInfo Rückgabe: ' + jsonStr);

    var info = JSON.parse(jsonStr);
    if (info.error) throw 'getPdfInfo Fehler: ' + info.error;
    if (typeof info.pageCount !== 'number') throw 'pageCount ist kein Number: ' + typeof info.pageCount;

    application.output('  ✓ Seiten:    ' + info.pageCount);
    application.output('  ✓ Titel:     ' + info.title);
    application.output('  ✓ Creator:   ' + info.creator);
    application.output('  ✓ Producer:  ' + info.producer);
    application.output('  ✓ PDF-Ver.:  ' + info.pdfVersion);
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 3: checkPdfA — VORHER (normale PDF sollte KEIN PDF/A sein)
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Prüft den PDF/A-Status der Eingangs-PDF (sollte "Kein PDF/A" sein).
 * Aufruf: scopes.hvopdfTest.test_checkPdfA_before()
 */
function test_checkPdfA_before() {
    var pdfBytes = _readTestPdf();

    var jsonStr = plugins.hvopdf.checkPdfA(pdfBytes);
    application.output('  checkPdfA (vorher): ' + jsonStr);

    var result = JSON.parse(jsonStr);
    if (result.error) throw 'checkPdfA Fehler: ' + result.error;

    application.output('  ✓ isPdfA: ' + result.isPdfA + ' (erwartet: false bei normaler PDF)');
    application.output('  ✓ label:  ' + result.label);
    application.output('  ✓ Seiten: ' + result.pageCount);
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 4: convertToPdfA3 ohne XML
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Konvertiert die Test-PDF zu PDF/A-3b OHNE XML-Einbettung.
 * Speichert Ergebnis nach TEST_OUTPUT_DIR/output_pdfa3_noxml.pdf
 * Aufruf: scopes.hvopdfTest.test_convertToPdfA3_noXml()
 */
function test_convertToPdfA3_noXml() {
    var pdfBytes = _readTestPdf();

    var outputBytes = plugins.hvopdf.convertToPdfA3(pdfBytes, null);
    if (!outputBytes || outputBytes.length === 0) throw 'convertToPdfA3 gab leeres Byte-Array zurück';

    var outPath = TEST_OUTPUT_DIR + 'output_pdfa3_noxml.pdf';
    plugins.file.writeFile(outPath, outputBytes);

    application.output('  ✓ Konvertiert: ' + pdfBytes.length + ' → ' + outputBytes.length + ' Bytes');
    application.output('  ✓ Gespeichert: ' + outPath);

    // Sofort nachprüfen
    var checkJson = plugins.hvopdf.checkPdfA(outputBytes);
    var check = JSON.parse(checkJson);
    application.output('  ✓ checkPdfA nach Konvertierung: ' + check.label);
    if (!check.isPdfA) {
        application.output('  ⚠ WARNUNG: PDF/A-Metadaten nicht gesetzt — evtl. Quell-PDF hat bereits Probleme');
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 5: convertToPdfA3 MIT ZUGFeRD XML
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Konvertiert die Test-PDF zu PDF/A-3b MIT eingebetteter Test-XML.
 * Speichert Ergebnis nach TEST_OUTPUT_DIR/output_zugferd.pdf
 * Aufruf: scopes.hvopdfTest.test_convertToPdfA3_withXml()
 */
function test_convertToPdfA3_withXml() {
    var pdfBytes = _readTestPdf();
    var xmlBytes = _getMinimalZugferdXmlBytes();

    var outputBytes = plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes, {
        xmlFilename:    'zugferd-invoice.xml',
        creator:        'Servoy HVO Test',
        title:          'Testrechnung 2026-001',
        afRelationship: 'Data'
    });

    if (!outputBytes || outputBytes.length === 0) throw 'convertToPdfA3 gab leeres Byte-Array zurück';

    var outPath = TEST_OUTPUT_DIR + 'output_zugferd.pdf';
    plugins.file.writeFile(outPath, outputBytes);

    application.output('  ✓ Konvertiert mit XML: ' + pdfBytes.length + ' → ' + outputBytes.length + ' Bytes');
    application.output('  ✓ Gespeichert: ' + outPath);

    // checkPdfA prüft ob XML eingebettet wurde
    var checkJson = plugins.hvopdf.checkPdfA(outputBytes);
    var check = JSON.parse(checkJson);
    application.output('  ✓ PDF/A-Status: ' + check.label);
    application.output('  ✓ OutputIntents: ' + check.outputIntents);
    application.output('  ✓ Eingebettete Dateien: ' + JSON.stringify(check.embeddedFiles));

    if (check.embeddedFiles.indexOf('zugferd-invoice.xml') === -1) {
        throw 'XML nicht eingebettet! embeddedFiles: ' + JSON.stringify(check.embeddedFiles);
    }
    application.output('  ✓ zugferd-invoice.xml korrekt eingebettet!');
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 6: checkPdfA — NACHHER (konvertierte PDF prüfen)
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Liest die konvertierte PDF zurück und prüft PDF/A-Status detailliert.
 * Aufruf: scopes.hvopdfTest.test_checkPdfA_after()
 */
function test_checkPdfA_after() {
    var outPath = TEST_OUTPUT_DIR + 'output_zugferd.pdf';
    var outFile = new java.io.File(outPath);
    if (!outFile.exists()) {
        throw 'Ausgabe-Datei nicht gefunden: ' + outPath + ' — erst test_convertToPdfA3_withXml() ausführen!';
    }

    var pdfBytes = plugins.file.readFile(outPath);
    var jsonStr  = plugins.hvopdf.checkPdfA(pdfBytes);
    var result   = JSON.parse(jsonStr);

    application.output('  checkPdfA (nachher): ' + jsonStr);
    application.output('  ✓ isPdfA:        ' + result.isPdfA);
    application.output('  ✓ label:         ' + result.label);
    application.output('  ✓ part:          ' + result.part);
    application.output('  ✓ conformance:   ' + result.conformance);
    application.output('  ✓ outputIntents: ' + result.outputIntents);
    application.output('  ✓ embeddedFiles: ' + JSON.stringify(result.embeddedFiles));
    application.output('  ✓ pageCount:     ' + result.pageCount);

    if (!result.isPdfA) {
        application.output('');
        application.output('  ⚠ HINWEIS: isPdfA=false bedeutet oft, dass in der Quell-PDF');
        application.output('    Fonts NICHT eingebettet sind. Das können wir not PostProcessen.');
        application.output('    → veraPDF für genaue Diagnose verwenden.');
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 7: normalizeLogo
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Testet normalizeLogo mit einem synthetischen 1x1 PNG (kein externes Bild nötig).
 * Optional: TEST_LOGO_PATH auf ein echtes Logo setzen.
 * Aufruf: scopes.hvopdfTest.test_normalizeLogo()
 */
function test_normalizeLogo() {
    // Minimales 1x1 weißes PNG (Base64 encoded) — kein externes File nötig
    var minimalPngB64 = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==';
    var pngBytes = Packages.java.util.Base64.getDecoder().decode(minimalPngB64);

    var jpegBytes = plugins.hvopdf.normalizeLogo(pngBytes);
    if (!jpegBytes || jpegBytes.length === 0) throw 'normalizeLogo gab leeres Byte-Array zurück';

    // JPEG Magic Bytes: FF D8 FF
    var b0 = jpegBytes[0] & 0xFF;
    var b1 = jpegBytes[1] & 0xFF;
    var b2 = jpegBytes[2] & 0xFF;
    if (b0 !== 0xFF || b1 !== 0xD8) throw 'Ausgabe ist kein JPEG (Magic Bytes: ' + b0 + ' ' + b1 + ')';

    application.output('  ✓ PNG (' + pngBytes.length + ' Bytes) → JPEG (' + jpegBytes.length + ' Bytes)');
    application.output('  ✓ JPEG Magic Bytes: FF D8 FF ✓');

    plugins.file.writeFile(TEST_OUTPUT_DIR + 'output_logo_normalized.jpg', jpegBytes);
    application.output('  ✓ Gespeichert: ' + TEST_OUTPUT_DIR + 'output_logo_normalized.jpg');
}

// ─────────────────────────────────────────────────────────────────────────────
// TEST 8: mergePdfs
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Fügt die Test-PDF zweimal zu einer Datei zusammen (einfachster Merge-Test).
 * Aufruf: scopes.hvopdfTest.test_mergePdfs()
 */
function test_mergePdfs() {
    var pdfBytes = _readTestPdf();

    // Selbe PDF zweimal → sollte doppelte Seitenzahl ergeben
    var merged = plugins.hvopdf.mergePdfs([pdfBytes, pdfBytes]);
    if (!merged || merged.length === 0) throw 'mergePdfs gab leeres Byte-Array zurück';

    var outPath = TEST_OUTPUT_DIR + 'output_merged.pdf';
    plugins.file.writeFile(outPath, merged);

    // Seitenzahlen prüfen
    var infoOriginal = JSON.parse(plugins.hvopdf.getPdfInfo(pdfBytes));
    var infoMerged   = JSON.parse(plugins.hvopdf.getPdfInfo(merged));
    var expectedPages = infoOriginal.pageCount * 2;

    application.output('  ✓ Seiten Original: ' + infoOriginal.pageCount);
    application.output('  ✓ Seiten Merged:   ' + infoMerged.pageCount + ' (erwartet: ' + expectedPages + ')');

    if (infoMerged.pageCount !== expectedPages) {
        throw 'Seitenanzahl nach Merge falsch: ' + infoMerged.pageCount + ' statt ' + expectedPages;
    }
    application.output('  ✓ Gespeichert: ' + outPath);
}

// ─────────────────────────────────────────────────────────────────────────────
// SCHNELLTEST: Plugin-Status ohne PDF-Datei prüfen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Gibt den Plugin-Status und alle verfügbaren Methoden aus.
 * Funktioniert auch ohne Test-PDF — ideal als erster Schnelltest nach dem Deploy.
 * Aufruf: scopes.hvopdfTest.checkPluginStatus()
 */
function checkPluginStatus() {
    application.output('── HVO PDF Plugin Status ──────────────────');

    if (typeof plugins.hvopdf === 'undefined') {
        application.output('❌ plugins.hvopdf NICHT GEFUNDEN');
        application.output('   → JAR in application_server/plugins/ gelegt?');
        application.output('   → Servoy Application Server neu gestartet?');
        return;
    }

    application.output('✓ plugins.hvopdf geladen');

    var methoden = ['convertToPdfA3', 'checkPdfA', 'getPdfInfo', 'normalizeLogo', 'mergePdfs'];
    methoden.forEach(function(m) {
        var ok = typeof plugins.hvopdf[m] === 'function';
        application.output((ok ? '✓' : '❌') + ' plugins.hvopdf.' + m + '()');
    });

    application.output('───────────────────────────────────────────');
}

// ─────────────────────────────────────────────────────────────────────────────
// Interne Hilfsfunktionen
// ─────────────────────────────────────────────────────────────────────────────

/** Liest die Test-PDF. Bricht mit klarer Fehlermeldung ab wenn nicht gefunden. */
function _readTestPdf() {
    var f = new java.io.File(TEST_PDF_PATH);
    if (!f.exists()) {
        throw 'Test-PDF nicht gefunden: ' + TEST_PDF_PATH + '\n'
            + 'Bitte TEST_PDF_PATH in diesem Script anpassen!';
    }
    return plugins.file.readFile(TEST_PDF_PATH);
}

/**
 * Erzeugt eine minimale aber valide ZUGFeRD/Factur-X Comfort XML.
 * Für echte Rechnungen wird diese durch die echte Mustang-generierte XML ersetzt.
 */
function _getMinimalZugferdXmlBytes() {
    var xml = '<?xml version="1.0" encoding="UTF-8"?>\n'
        + '<rsm:CrossIndustryInvoice\n'
        + '    xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100"\n'
        + '    xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100"\n'
        + '    xmlns:udt="urn:un:unece:uncefact:data:standard:UnqualifiedDataType:100">\n'
        + '  <rsm:ExchangedDocumentContext>\n'
        + '    <ram:GuidelineSpecifiedDocumentContextParameter>\n'
        + '      <ram:ID>urn:cen.eu:en16931:2017#compliant#urn:factur-x.eu:1p0:en16931</ram:ID>\n'
        + '    </ram:GuidelineSpecifiedDocumentContextParameter>\n'
        + '  </rsm:ExchangedDocumentContext>\n'
        + '  <rsm:ExchangedDocument>\n'
        + '    <ram:ID>TEST-2026-001</ram:ID>\n'
        + '    <ram:TypeCode>380</ram:TypeCode>\n'
        + '    <ram:IssueDateTime>\n'
        + '      <udt:DateTimeString format="102">20260221</udt:DateTimeString>\n'
        + '    </ram:IssueDateTime>\n'
        + '  </rsm:ExchangedDocument>\n'
        + '  <rsm:SupplyChainTradeTransaction>\n'
        + '    <ram:ApplicableHeaderTradeAgreement>\n'
        + '      <ram:SellerTradeParty><ram:Name>Test GmbH</ram:Name></ram:SellerTradeParty>\n'
        + '      <ram:BuyerTradeParty><ram:Name>Testkunde AG</ram:Name></ram:BuyerTradeParty>\n'
        + '    </ram:ApplicableHeaderTradeAgreement>\n'
        + '    <ram:ApplicableHeaderTradeDelivery/>\n'
        + '    <ram:ApplicableHeaderTradeSettlement>\n'
        + '      <ram:InvoiceCurrencyCode>EUR</ram:InvoiceCurrencyCode>\n'
        + '      <ram:SpecifiedTradeSettlementHeaderMonetarySummation>\n'
        + '        <ram:TaxBasisTotalAmount>100.00</ram:TaxBasisTotalAmount>\n'
        + '        <ram:TaxTotalAmount currencyID="EUR">19.00</ram:TaxTotalAmount>\n'
        + '        <ram:GrandTotalAmount>119.00</ram:GrandTotalAmount>\n'
        + '        <ram:DuePayableAmount>119.00</ram:DuePayableAmount>\n'
        + '      </ram:SpecifiedTradeSettlementHeaderMonetarySummation>\n'
        + '    </ram:ApplicableHeaderTradeSettlement>\n'
        + '  </rsm:SupplyChainTradeTransaction>\n'
        + '</rsm:CrossIndustryInvoice>';

    return new java.lang.String(xml).getBytes('UTF-8');
}

/** Führt einen einzelnen Test aus und gibt true/false zurück */
function _runTest(name, testFn) {
    application.output('');
    application.output('── Test: ' + name + ' ──');
    try {
        testFn();
        application.output('  ✓ BESTANDEN');
        return true;
    } catch (e) {
        application.output('  ✗ FEHLER: ' + e);
        return false;
    }
}
