# hvo-pdf-plugin

Servoy plugin for PDF/A-3b conversion and ZUGFeRD / Factur-X e-invoice embedding.

## Features

| Method | Description |
|---|---|
| `plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes)` | Convert PDF to PDF/A-3b, optionally embed a ZUGFeRD/Factur-X XML |
| `plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes, options)` | Same with options: `xmlFilename`, `creator`, `title`, `afRelationship` |
| `plugins.hvopdf.checkPdfA(pdfBytes)` | Check PDF/A conformance — returns JSON with `isPdfA`, `level`, `label`, `embeddedFiles` |
| `plugins.hvopdf.getPdfInfo(pdfBytes)` | Read PDF metadata — returns JSON with page count, author, title, PDF/A status |
| `plugins.hvopdf.normalizeLogo(imageBytes)` | Normalize image to RGB JPEG (no alpha, max 500×500 px) for PDF/A embedding |
| `plugins.hvopdf.mergePdfs(pdfArray)` | Merge an array of PDF byte arrays into one PDF |

## Requirements

- Servoy 2024.3 or newer
- Java 11+

## Build

```bash
mvn clean package
```

Output: `target/hvo-pdf-plugin-1.0.0.jar`

Deploy by copying to `<servoy>/application_server/plugins/`.

## Usage Example

```javascript
// Convert invoice PDF to PDF/A-3b with embedded ZUGFeRD XML
var pdfBytes = plugins.file.readFile('C:/temp/rechnung.pdf');
var xmlBytes = plugins.file.readFile('C:/temp/zugferd.xml');

var pdfa3 = plugins.hvopdf.convertToPdfA3(pdfBytes, xmlBytes, {
    xmlFilename:    'factur-x.xml',
    creator:        'My Company',
    title:          'Invoice 2026-001',
    afRelationship: 'Data'
});

plugins.file.writeFile('C:/temp/rechnung_zugferd.pdf', pdfa3);

// Verify
var info = JSON.parse(plugins.hvopdf.checkPdfA(pdfa3));
application.output(info.label);           // "PDF/A-3B"
application.output(info.embeddedFiles);   // ["factur-x.xml"]
```

## License

MIT
