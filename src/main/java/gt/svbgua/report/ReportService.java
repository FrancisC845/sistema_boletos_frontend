package gt.svbgua.report;


public class ReportService {


  public static void verReporteVentas(java.util.List<java.util.Map<String,Object>> data) {
    try {
        var urlJasper = ReportService.class.getResource("/reports/BJasper.jasper");
        var urlJrxml  = ReportService.class.getResource("/reports/BJasper.jrxml");

        net.sf.jasperreports.engine.JasperReport report = null;
        if (urlJasper != null) {
            try (var in = ReportService.class.getResourceAsStream("/reports/BJasper.jasper")) {
                report = (net.sf.jasperreports.engine.JasperReport)
                        net.sf.jasperreports.engine.util.JRLoader.loadObject(in);
            }
        }

        if (report == null) {
            if (urlJrxml == null) {
                javax.swing.JOptionPane.showMessageDialog(null,
                    """
                    No se encontr\u00f3 el reporte en resources.
                    jasper=""" + urlJasper + "\n" +
                    "jrxml=" + urlJrxml + "\n" +
                    "Asegura src/main/resources/reports/BJasper.jrxml");
                return;
            }
            try (var in = ReportService.class.getResourceAsStream("/reports/BJasper.jrxml")) {
                report = net.sf.jasperreports.engine.JasperCompileManager.compileReport(in);
            }
        }

        var params = new java.util.HashMap<String,Object>();
        var ds = new net.sf.jasperreports.engine.data.JRBeanCollectionDataSource(data);

        var jp = net.sf.jasperreports.engine.JasperFillManager.fillReport(report, params, ds);
        net.sf.jasperreports.view.JasperViewer.viewReport(jp, false);
        
        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
chooser.setDialogTitle("Guardar Reporte como PDF");
chooser.setSelectedFile(new java.io.File("Reporte_Ventas.pdf"));
int result = chooser.showSaveDialog(null);

if (result == javax.swing.JFileChooser.APPROVE_OPTION) {
    java.io.File selectedFile = chooser.getSelectedFile();
    net.sf.jasperreports.engine.JasperExportManager.exportReportToPdfFile(jp, selectedFile.getAbsolutePath());
    javax.swing.JOptionPane.showMessageDialog(null,
        "✅ Reporte exportado correctamente:\n" + selectedFile.getAbsolutePath());
}

    } catch (Exception e) {
        e.printStackTrace();
        javax.swing.JOptionPane.showMessageDialog(null, "Error al generar el reporte: " + e.getMessage());
    }
}
}

