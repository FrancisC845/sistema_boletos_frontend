package gt.svbgua.ui.panels.ventas;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShoppingCartPanel extends JPanel {

    public static class Item {
        public final String zona;
        public final int cantidad;
        public final double precioUnitario;
        public Item(String zona, int cantidad, double precioUnitario) {
            this.zona = zona; this.cantidad = cantidad; this.precioUnitario = precioUnitario;
        }
    }

    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JLabel totalLabel;
    private final Map<String, Double> zonePrices = new LinkedHashMap<>(); // opcional

    public ShoppingCartPanel() {
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(400, 400));

        tableModel = new DefaultTableModel(new Object[]{"Zona", "Cantidad", "Precio Unitario", "Subtotal"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return column == 1; } // solo cantidad
            @Override public Class<?> getColumnClass(int columnIndex) {
                return switch (columnIndex) {
                    case 1 -> Integer.class;
                    case 2, 3 -> Double.class;
                    default -> String.class;
                };
            }
        };

        table = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(table);
        add(scrollPane, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        totalLabel = new JLabel("Total: Q0.00");
        totalLabel.setFont(new Font("Arial", Font.BOLD, 16));
        bottomPanel.add(totalLabel, BorderLayout.WEST);

        JPanel buttonPanel = new JPanel();
        JButton removeButton = new JButton("Eliminar Seleccionado");
        JButton checkoutButton = new JButton("Finalizar Compra");
        buttonPanel.add(removeButton);
        buttonPanel.add(checkoutButton);
        bottomPanel.add(buttonPanel, BorderLayout.EAST);
        add(bottomPanel, BorderLayout.SOUTH);

        // Ejemplos 
        zonePrices.put("S123", 150.0);
        zonePrices.put("S124", 180.0);
        zonePrices.put("S125", 200.0);
        zonePrices.put("S126", 220.0);

        removeButton.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r != -1) {
                tableModel.removeRow(r);
                actualizarTotal();
            }
        });

        checkoutButton.addActionListener(e -> {
            if (tableModel.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "El carrito está vacío.");
                return;
            }
            JOptionPane.showMessageDialog(this, "Compra finalizada.\n" + totalLabel.getText());
            limpiar();
        });


        tableModel.addTableModelListener(e -> {
            if (e.getColumn() == 1 && e.getFirstRow() >= 0) {
                int row = e.getFirstRow();
                Integer cantidad = (Integer) tableModel.getValueAt(row, 1);
                if (cantidad == null || cantidad < 1) {
                    cantidad = 1;
                    tableModel.setValueAt(1, row, 1);
                }
                Double precio = safeDouble(tableModel.getValueAt(row, 2), 0.0);
                tableModel.setValueAt(precio * cantidad, row, 3);
                actualizarTotal();
            }
        });
    }


    public void agregarProducto(String zona, int cantidad, double precioUnitario) {
        if (zona == null || zona.isBlank() || cantidad <= 0 || precioUnitario <= 0) return;
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            String z = String.valueOf(tableModel.getValueAt(i, 0));
            if (zona.equals(z)) {
                int cantActual = safeInt(tableModel.getValueAt(i, 1), 0);
                double precioActual = safeDouble(tableModel.getValueAt(i, 2), 0.0);
                if (Math.abs(precioActual - precioUnitario) > 1e-6) {
                    tableModel.setValueAt(precioUnitario, i, 2);
                }
                int nueva = cantActual + cantidad;
                tableModel.setValueAt(nueva, i, 1);
                tableModel.setValueAt(precioUnitario * nueva, i, 3);
                actualizarTotal();
                return;
            }
        }

        // Nueva fila
        double subtotal = precioUnitario * cantidad;
        tableModel.addRow(new Object[]{zona, cantidad, precioUnitario, subtotal});
        actualizarTotal();
    }

    public void agregarZona(String zona) {
        if (zona == null) return;
        double precio = zonePrices.getOrDefault(zona, 0.0);
        if (precio <= 0) return;
        agregarProducto(zona, 1, precio);
    }

    public List<Item> getItems() {
        List<Item> list = new ArrayList<>();
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            String zona = String.valueOf(tableModel.getValueAt(i, 0));
            int cantidad = safeInt(tableModel.getValueAt(i, 1), 0);
            double precioUnitario = safeDouble(tableModel.getValueAt(i, 2), 0.0);
            if (cantidad > 0 && precioUnitario > 0) {
                list.add(new Item(zona, cantidad, precioUnitario));
            }
        }
        return list;
    }

    /** Limpia el carrito. */
    public void limpiar() {
        tableModel.setRowCount(0);
        actualizarTotal();
    }

    // === Utilidades ===
    private void actualizarTotal() {
        double total = 0.0;
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            total += safeDouble(tableModel.getValueAt(i, 3), 0.0);
        }
        totalLabel.setText(String.format("Total: Q%.2f", total));
    }

    private static double safeDouble(Object v, double def) {
        try {
            if (v instanceof Double d) return d;
            if (v instanceof Number n) return n.doubleValue();
            return Double.parseDouble(String.valueOf(v));
        } catch (Exception e) { return def; }
    }

    private static int safeInt(Object v, int def) {
        try {
            if (v instanceof Integer i) return i;
            if (v instanceof Number n) return n.intValue();
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) { return def; }
    }
}
