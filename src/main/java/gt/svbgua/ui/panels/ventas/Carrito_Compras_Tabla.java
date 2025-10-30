package gt.svbgua.ui.panels.ventas;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class Carrito_Compras_Tabla extends JPanel {

    private final JTable tblCarrito;
    private final DefaultTableModel modeloCarrito;
    private final java.text.NumberFormat formatoQuetzal = java.text.NumberFormat.getCurrencyInstance(new Locale("es", "GT"));

    private final Map<Integer, JSpinner> spinnersPorFila = new HashMap<>();

    // Icono de eliminar
    private final ImageIcon iconoEliminar;

    public int getRowCountCarrito() {
        return modeloCarrito.getRowCount() - 1;
    }
    
    public Carrito_Compras_Tabla() {
        setLayout(new BorderLayout());

        // Cargar icono desde resources
        iconoEliminar = new ImageIcon(getClass().getResource("/icono.png"));

        String[] columnas = {"Producto", "Cantidad", "Precio Unit.", "Subtotal", "Eliminar"};
        modeloCarrito = new DefaultTableModel(null, columnas) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column != 3; // subtotal no editable
            }
        };

        tblCarrito = new JTable(modeloCarrito) {
            @Override
            public TableCellEditor getCellEditor(int row, int column) {
                if (column == 1) {
                    return new SpinnerEditor(row);
                } else if (column == 4) {
                    return new ButtonEditorEliminar(this, iconoEliminar);
                }
                return super.getCellEditor(row, column);
            }
        };
        tblCarrito.setRowHeight(30);

        // Renderer para columna eliminar
        tblCarrito.getColumnModel().getColumn(4).setCellRenderer(new ButtonRenderer(iconoEliminar));

        // Fila TOTAL
        modeloCarrito.addRow(new Object[]{"", "", "TOTAL", "Q 0.00", ""});

        JScrollPane scroll = new JScrollPane(tblCarrito);
        add(scroll, BorderLayout.CENTER);
    }

    class SpinnerEditor extends AbstractCellEditor implements TableCellEditor {
        private final JSpinner spinner;

        public SpinnerEditor(int row) {
            spinner = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
            spinner.addChangeListener(e -> {
                int cantidad = (int) spinner.getValue();
                double precioUnit = 0;
                Object val = modeloCarrito.getValueAt(row, 2);
                if (val != null) {
                    try { precioUnit = Double.parseDouble(val.toString()); } catch (NumberFormatException ignored) {}
                }
                modeloCarrito.setValueAt(precioUnit * cantidad, row, 3);
                recalcularTotal();
            });
            spinnersPorFila.put(row, spinner);
        }

        @Override
        public Object getCellEditorValue() { return spinner.getValue(); }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            spinner.setValue(value != null ? value : 1);
            return spinner;
        }
    }

    static class ButtonRenderer extends JButton implements TableCellRenderer {
        private final ImageIcon iconNormal;
        private final ImageIcon iconDisabled;

        public ButtonRenderer(ImageIcon icon) {
            this.iconNormal = icon;

            // Crear versión gris y transparente para fila TOTAL
            Image img = icon.getImage();
            Image grayImg = new BufferedImage(img.getWidth(null), img.getHeight(null), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = (Graphics2D) grayImg.getGraphics();
            g2.drawImage(img, 0, 0, null);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_ATOP, 0.4f));
            g2.setColor(Color.GRAY);
            g2.fillRect(0, 0, img.getWidth(null), img.getHeight(null));
            g2.dispose();
            this.iconDisabled = new ImageIcon(grayImg);

            setOpaque(true);
            setBorderPainted(false);
            setContentAreaFilled(false);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            int lastRow = table.getRowCount() - 1;
            if (row == lastRow) {
                setIcon(iconDisabled);
                setEnabled(false);
            } else {
                setIcon(iconNormal);
                setEnabled(true);
            }
            return this;
        }
    }

    static class ButtonEditorEliminar extends AbstractCellEditor implements TableCellEditor {
        private final JButton btnEliminar;
        private final JTable table;
        private int currentRow;

        public ButtonEditorEliminar(JTable table, ImageIcon icon) {
            this.table = table;
            btnEliminar = new JButton(icon);
            btnEliminar.setFocusPainted(false);
            btnEliminar.setBorderPainted(false);
            btnEliminar.setContentAreaFilled(false);
            btnEliminar.addActionListener(e -> {
                fireEditingStopped();
                DefaultTableModel model = (DefaultTableModel) table.getModel();
                int lastRow = model.getRowCount() - 1;
                if (currentRow >= 0 && currentRow < lastRow) {
                    model.removeRow(currentRow);
                    recalcularTotal(model, table);
                }
            });
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            this.currentRow = row;
            int lastRow = table.getRowCount() - 1;
            if (row == lastRow) return null; // TOTAL no editable
            return btnEliminar;
        }

        @Override
        public Object getCellEditorValue() { return null; }

        private void recalcularTotal(DefaultTableModel model, JTable table) {
            int lastRow = model.getRowCount() - 1;
            double total = 0;
            for (int i = 0; i < lastRow; i++) {
                Object val = table.getValueAt(i, 3);
                if (val != null) {
                    try { total += Double.parseDouble(val.toString()); } catch (NumberFormatException ignored) {}
                }
            }
            model.setValueAt("TOTAL", lastRow, 0);
            model.setValueAt("", lastRow, 1);
            model.setValueAt("", lastRow, 2);
            model.setValueAt(total, lastRow, 3);
        }
    }

    public void agregarProducto(String nombre, int cantidad, double precioUnitario) {
        int lastRow = modeloCarrito.getRowCount() - 1;
        modeloCarrito.insertRow(lastRow, new Object[]{nombre, cantidad, precioUnitario, precioUnitario * cantidad, ""});
        recalcularTotal();
    }

    private void recalcularTotal() {
        int lastRow = modeloCarrito.getRowCount() - 1;
        double total = 0;
        for (int i = 0; i < lastRow; i++) {
            Object val = modeloCarrito.getValueAt(i, 3);
            if (val != null) {
                try { total += Double.parseDouble(val.toString()); } catch (NumberFormatException ignored) {}
            }
        }
        modeloCarrito.setValueAt("TOTAL", lastRow, 0);
        modeloCarrito.setValueAt(formatoQuetzal.format(total), lastRow, 3);
        modeloCarrito.setValueAt("", lastRow, 1);
        modeloCarrito.setValueAt("", lastRow, 2);
    }
    public java.util.List<FilaCarrito> getItems() {
    java.util.List<FilaCarrito> items = new java.util.ArrayList<>();
    int lastRow = modeloCarrito.getRowCount() - 1; // la última es TOTAL
    for (int i = 0; i < lastRow; i++) {
        String zona = String.valueOf(modeloCarrito.getValueAt(i, 0));

        int cantidad = 0;
        Object cVal = modeloCarrito.getValueAt(i, 1);
        if (cVal != null) {
            try { cantidad = Integer.parseInt(String.valueOf(cVal)); } catch (Exception ignored) {}
        }

        double precioUnit = 0.0;
        Object pVal = modeloCarrito.getValueAt(i, 2);
        if (pVal != null) {
            try { precioUnit = Double.parseDouble(String.valueOf(pVal)); } catch (Exception ignored) {}
        }

        if (zona != null && !zona.isBlank() && cantidad > 0) {
            items.add(new FilaCarrito(zona, cantidad, precioUnit));
        }
    }
    return items;
}

// Limpia el carrito (deja una fila TOTAL en blanco y recalcula)
public void limpiar() {
    while (modeloCarrito.getRowCount() > 0) {
        modeloCarrito.removeRow(0);
    }
    // Fila TOTAL vacía
    modeloCarrito.addRow(new Object[]{"", "", "TOTAL", "Q 0.00", ""});
}

public static class FilaCarrito {
    public final String zona;
    public final int cantidad;
    public final double precioUnitario;
    public FilaCarrito(String zona, int cantidad, double precioUnitario) {
        this.zona = zona;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }
}
    
}
