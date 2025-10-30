package gt.svbgua.util;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.swing.*;
import javax.swing.table.TableModel;
import java.io.*;

public class ExcelExporter {

    public static void exportJTableToXLSX(JTable table, File file) throws Exception {
        String path = file.getAbsolutePath();
        if (!path.toLowerCase().endsWith(".xlsx")) file = new File(path + ".xlsx");
        TableModel m = table.getModel();

        try (Workbook wb = new XSSFWorkbook(); FileOutputStream out = new FileOutputStream(file)) {
            Sheet sheet = wb.createSheet("Datos");
            CellStyle headerStyle = wb.createCellStyle();
            Font bold = wb.createFont(); bold.setBold(true); headerStyle.setFont(bold);

            // Encabezados
            Row header = sheet.createRow(0);
            for (int c = 0; c < m.getColumnCount(); c++) {
                Cell cell = header.createCell(c);
                cell.setCellValue(m.getColumnName(c));
                cell.setCellStyle(headerStyle);
            }

            // Filas
            for (int r = 0; r < m.getRowCount(); r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < m.getColumnCount(); c++) {
                    Object val = m.getValueAt(r, c);
                    Cell cell = row.createCell(c);
                    if (val == null) cell.setBlank();
                    else if (val instanceof Number) cell.setCellValue(((Number) val).doubleValue());
                    else if (val instanceof java.util.Date) {
                        cell.setCellValue((java.util.Date) val);
                        CellStyle dateStyle = wb.createCellStyle();
                        dateStyle.setDataFormat(wb.getCreationHelper()
                                .createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
                        cell.setCellStyle(dateStyle);
                    } else {
                        cell.setCellValue(val.toString());
                    }
                }
            }

            for (int c = 0; c < m.getColumnCount(); c++) sheet.autoSizeColumn(c);
            wb.write(out);
        }
    }
    public static void exportWithChooser(JTable table, java.awt.Component parent) {
        JFileChooser ch = new JFileChooser();
        ch.setDialogTitle("Exportar a Excel (.xlsx)");
        if (ch.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
            try {
                exportJTableToXLSX(table, ch.getSelectedFile());
                JOptionPane.showMessageDialog(parent, "Exportado correctamente.");
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(parent, "Error exportando: " + ex.getMessage());
            }
        }
    }
}
