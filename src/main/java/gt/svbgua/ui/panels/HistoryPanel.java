package gt.svbgua.ui.panels;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.toedter.calendar.JDateChooser;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperPrint;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

public class HistoryPanel extends JPanel {
    private final ApiClient api;
    private final AuthSession session;

    private final JTable table = new JTable(new DefaultTableModel(
            new Object[]{"ID Venta", "Usuario", "Boletos", "Total", "Fecha"}, 0));

    private final JCheckBox chkRango = new JCheckBox("Rango");
    private final JDateChooser dcDesde = new JDateChooser();
    private final JDateChooser dcHasta = new JDateChooser();
    private final DefaultListModel<LocalDate> fechasModel = new DefaultListModel<>();
    private final JList<LocalDate> lstFechas = new JList<>(fechasModel);
    private final JButton btnAgregarFecha = new JButton("Agregar fecha");
    private final JButton btnQuitarFecha = new JButton("Quitar fecha");

    public HistoryPanel(ApiClient api, AuthSession session) {
        this.api = api;
        this.session = session;

        setLayout(new BorderLayout(10,10));
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));

        // ---------- TOOLBAR ----------
        JToolBar toolbar = new JToolBar();
        toolbar.setFloatable(false);

        JButton btnActualizar = new JButton("Actualizar");
        btnActualizar.addActionListener(e -> loadVentas());
        toolbar.add(btnActualizar);
        toolbar.addSeparator();

        toolbar.add(new JLabel("  Desde: "));
        dcDesde.setDateFormatString("yyyy-MM-dd");
        toolbar.add(dcDesde);

        toolbar.add(new JLabel("  Hasta: "));
        dcHasta.setDateFormatString("yyyy-MM-dd");
        toolbar.add(dcHasta);

        chkRango.setToolTipText("Usar Rango (Desde/Hasta). Si no, usa fechas específicas");
        toolbar.add(chkRango);
        toolbar.addSeparator();

        btnAgregarFecha.setToolTipText("Agregar la fecha ‘Desde’ a la lista de fechas específicas");
        btnAgregarFecha.addActionListener(e -> {
            Date d = dcDesde.getDate();
            if (d != null) {
                LocalDate ld = d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                if (!fechasModel.contains(ld)) fechasModel.addElement(ld);
            }
        });
        toolbar.add(btnAgregarFecha);

        btnQuitarFecha.addActionListener(e -> {
            for (LocalDate sel : lstFechas.getSelectedValuesList()) {
                fechasModel.removeElement(sel);
            }
        });
        toolbar.add(btnQuitarFecha);
        toolbar.addSeparator();

        JButton btnReporte = new JButton("Reportes (PDF)");
        btnReporte.addActionListener(e -> generarReporteFiltradoYPdf());
        toolbar.add(btnReporte);

        add(toolbar, BorderLayout.NORTH);

        // Panel principal
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setLeftComponent(new JScrollPane(table));
        split.setRightComponent(buildFechasPanel());
        split.setResizeWeight(1.0);
        add(split, BorderLayout.CENTER);

        loadVentas();
    }

    private JComponent buildFechasPanel() {
        JPanel p = new JPanel(new BorderLayout(5,5));
        p.setBorder(BorderFactory.createTitledBorder("Fechas específicas (opcional)"));
        lstFechas.setVisibleRowCount(8);
        p.add(new JScrollPane(lstFechas), BorderLayout.CENTER);
        JButton btnClear = new JButton("Limpiar");
        btnClear.addActionListener(e -> fechasModel.clear());
        p.add(btnClear, BorderLayout.SOUTH);
        return p;
    }

    /* ===================== CARGA DE VENTAS ===================== */

    private void loadVentas() {
        try {
            JsonArray arr = api.listarVentas(session);
            var m = (DefaultTableModel) table.getModel();
            m.setRowCount(0);

            for (var el : arr) {
                JsonObject o = el.getAsJsonObject();

                int idVenta = o.get("id_venta").getAsInt();
                int idUsuario = o.get("id_usuario").getAsInt();
                double total = o.get("total_venta").getAsDouble();
                String fecha = o.get("fecha_venta").getAsString();

                int boletos = 0;
                if (o.has("cantidad") && !o.get("cantidad").isJsonNull()) {
                    try { boletos = o.get("cantidad").getAsInt(); } catch (Exception ignored) {}
                }
                m.addRow(new Object[]{ idVenta, idUsuario, boletos, total, fecha });
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    /* ===================== REPORTES Y PDF ===================== */

    private void generarReporteFiltradoYPdf() {
        try {
            JsonArray arr = api.listarVentas(session);

            Set<LocalDate> fechasSeleccionadas = new LinkedHashSet<>();
            for (int i = 0; i < fechasModel.size(); i++) fechasSeleccionadas.add(fechasModel.get(i));

            LocalDate dDesde = toLocalDate(dcDesde.getDate());
            LocalDate dHasta = toLocalDate(dcHasta.getDate());

            List<Map<String,Object>> filas = new ArrayList<>();
            for (var el : arr) {
                JsonObject o = el.getAsJsonObject();
                LocalDate fecha = parseFechaToLocalDate(o.get("fecha_venta").getAsString());
                if (fecha == null) continue;

                boolean incluye;
                if (chkRango.isSelected()) {
                    if (dDesde == null && dHasta == null) incluye = true;
                    else if (dDesde == null) incluye = !fecha.isAfter(dHasta);
                    else if (dHasta == null) incluye = !fecha.isBefore(dDesde);
                    else incluye = (!fecha.isBefore(dDesde) && !fecha.isAfter(dHasta));
                } else {
                    incluye = fechasSeleccionadas.isEmpty() || fechasSeleccionadas.contains(fecha);
                }

                if (incluye) {
                    Map<String,Object> row = new HashMap<>();
                    row.put("id_venta", o.get("id_venta").getAsInt());
                    row.put("id_usuario", o.get("id_usuario").getAsInt());
                    row.put("total_venta", o.get("total_venta").getAsDouble());
                    row.put("fecha_venta", toTimestamp(o.get("fecha_venta").getAsString()));
                    row.put("createdAt", o.has("createdAt") ? o.get("createdAt").getAsString() : null);
                    row.put("updatedAt", o.has("updatedAt") ? o.get("updatedAt").getAsString() : null);
                    row.put("cantidad", o.has("cantidad") ? o.get("cantidad").getAsInt() : null);
                    filas.add(row);
                }
            }

            if (filas.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No hay ventas para el filtro seleccionado.");
                return;
            }

            net.sf.jasperreports.engine.JasperReport report = null;
            try (var inJasper = getClass().getResourceAsStream("/reports/BJasper.jasper")) {
                if (inJasper != null) {
                    report = (net.sf.jasperreports.engine.JasperReport)
                            net.sf.jasperreports.engine.util.JRLoader.loadObject(inJasper);
                }
            }

            if (report == null) {
                try (var in = getClass().getResourceAsStream("/reports/BJasper.jrxml")) {
                    if (in == null) throw new IllegalStateException("No se encontró /reports/BJasper.(jasper|jrxml)");
                    report = net.sf.jasperreports.engine.JasperCompileManager.compileReport(in);
                }
            }

            var params = new HashMap<String,Object>();
            var ds = new net.sf.jasperreports.engine.data.JRBeanCollectionDataSource(filas);
            JasperPrint jp = net.sf.jasperreports.engine.JasperFillManager.fillReport(report, params, ds);

            JFileChooser ch = new JFileChooser();
            ch.setDialogTitle("Guardar Reporte (PDF)");
            ch.setSelectedFile(new File("Reporte_Ventas.pdf"));
            int r = ch.showSaveDialog(this);
            if (r == JFileChooser.APPROVE_OPTION) {
                File f = ch.getSelectedFile();
                String out = f.getAbsolutePath().toLowerCase().endsWith(".pdf")
                        ? f.getAbsolutePath()
                        : f.getAbsolutePath() + ".pdf";
                JasperExportManager.exportReportToPdfFile(jp, out);
                JOptionPane.showMessageDialog(this, "PDF exportado:\n" + out);
            }

            net.sf.jasperreports.view.JasperViewer.viewReport(jp, false);

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error al generar/exportar: " + ex.getMessage());
        }
    }

    /* ===================== HELPERS ===================== */

    private static LocalDate toLocalDate(Date d) {
        if (d == null) return null;
        return d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static LocalDate parseFechaToLocalDate(String s) {
        if (s == null || s.isBlank()) return null;
        s = s.trim();
        try {
            if (s.endsWith("Z") || s.contains("+")) {
                return Instant.parse(s).atZone(ZoneId.systemDefault()).toLocalDate();
            }
        } catch (Exception ignored) {}
        try {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd['T'][' ' ]HH:mm:ss[.SSS]");
            return LocalDateTime.parse(s.replace(' ', 'T'), fmt).toLocalDate();
        } catch (Exception ignored) {}
        try {
            return LocalDate.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        } catch (Exception ignored) {}
        return null;
    }

    private static Timestamp toTimestamp(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            if (s.endsWith("Z") || s.contains("+")) {
                return Timestamp.from(Instant.parse(s));
            }
        } catch (Exception ignored) {}
        try {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd['T'][' ' ]HH:mm:ss[.SSS]");
            LocalDateTime ldt = LocalDateTime.parse(s.replace(' ', 'T'), fmt);
            return Timestamp.valueOf(ldt);
        } catch (Exception ignored) {}
        try {
            LocalDate d = LocalDate.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            return Timestamp.valueOf(d.atStartOfDay());
        } catch (Exception ignored) {}
        return null;
    }
}
