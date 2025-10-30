package gt.svbgua.ui.panels.administracion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.RowFilter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Igual al patrón de Panel_Usuarios:
 * - Toolbar con Buscar/Refrescar (izq) y Nuevo/Editar/Eliminar (der)
 * - Formulario a la derecha para Crear/Editar SIN abrir diálogo
 * - Botones con mismo estilo (stylePrimary/styleOutlined)
 */
public class Panel_Estadios extends JPanel {

    private final ApiClient api;
    private final AuthSession session;
    private final boolean isAdmin;

    // Tabla de localidades
    private final JTable tblLocalidades = new JTable();

    // Toolbar: estadio + búsqueda
    private final JComboBox<EstadioItem> tEstadio = new JComboBox<>();
    private final JTextField tBuscar = new JTextField(24);
    private final JButton tBtnBuscar = new JButton("Buscar");
    private final JButton tBtnRefrescar = new JButton("Refrescar");

    // Botones de acciones (toolbar derecha)
    private final JButton tBtnNuevo = new JButton("➕ Nuevo");
    private final JButton tBtnEditar = new JButton("✏️ Editar");
    private final JButton tBtnEliminar = new JButton("🗑️ Eliminar");

    // Formulario (crear/editar)
    private final JTextField lNombre  = new JTextField(24);
    private final JTextField lPrecio  = new JTextField(12);

    private final JButton lCrear = new JButton("Crear localidad");
    private final JButton lRefrescar = new JButton("Actualizar listado");
    private final JButton lGuardarCambios = new JButton("Guardar cambios");

    // Edición
    private Integer lEditId = null;

    // Item para el combo de estadio
    private static class EstadioItem {
        final Integer id;
        final String nombre;
        EstadioItem(Integer id, String nombre) { this.id = id; this.nombre = nombre; }
        @Override public String toString() { return nombre; }
    }

    public Panel_Estadios(ApiClient api, AuthSession session, boolean isAdmin) {
        this.api = api;
        this.session = session;
        this.isAdmin = isAdmin;

        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(12,12,12,12));
        setBackground(Color.WHITE);

        // Header
        JPanel header = buildHeader("Estadios", "Catálogo de recintos y localidades");
        add(header, BorderLayout.NORTH);

        // Toolbar
        JPanel toolbar = buildToolbar();

        // Card tabla
        JPanel cardTable = createCard();
        JScrollPane sp = new JScrollPane(tblLocalidades);
        styleTable(tblLocalidades);
        cardTable.add(toolbar, BorderLayout.NORTH);
        cardTable.add(sp, BorderLayout.CENTER);

        // Card formulario
        JPanel cardForm = createCard();
        cardForm.add(buildForm(), BorderLayout.CENTER);

        // Split
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, cardTable, cardForm);
        split.setResizeWeight(0.62);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        // Listeners
        lCrear.addActionListener(e -> crearLocalidad());
        lRefrescar.addActionListener(e -> cargarLocalidades());
        lGuardarCambios.addActionListener(e -> guardarEdicionLocalidad());

        tBtnBuscar.addActionListener(e -> aplicarFiltro());
        tBtnRefrescar.addActionListener(e -> { tBuscar.setText(""); cargarLocalidades(); });
        tBuscar.getDocument().addDocumentListener(new SimpleDocumentListener() {
            @Override public void update(DocumentEvent e) { aplicarFiltro(); }
        });
        tEstadio.addItemListener(e -> {
            if (e.getStateChange() == java.awt.event.ItemEvent.SELECTED) cargarLocalidades();
        });

        tBtnNuevo.addActionListener(e -> {
            lEditId = null;
            lNombre.setText("");
            lPrecio.setText("");
            lNombre.requestFocusInWindow();
        });
        tBtnEditar.addActionListener(e -> pasarFilaAFormulario());
        tBtnEliminar.addActionListener(e -> eliminarLocalidadSeleccionadaBD());

        if (!isAdmin) {
            lCrear.setEnabled(false);
            lGuardarCambios.setEnabled(false);
            tBtnNuevo.setEnabled(false);
            tBtnEditar.setEnabled(false);
            tBtnEliminar.setEnabled(false);
            lNombre.setEnabled(false);
            lPrecio.setEnabled(false);
            lCrear.setToolTipText("Solo un administrador puede crear.");
            lGuardarCambios.setToolTipText("Solo un administrador puede editar.");
        }

        configurarTabla();
        cargarEstadiosCombo();
        cargarLocalidades();

        // Atajos
        bindShortcut(this, "nuevo", KeyStroke.getKeyStroke(KeyEvent.VK_N, KeyEvent.CTRL_DOWN_MASK), () -> tBtnNuevo.doClick());
        bindShortcut(this, "editar", KeyStroke.getKeyStroke(KeyEvent.VK_E, KeyEvent.CTRL_DOWN_MASK), this::pasarFilaAFormulario);
        bindShortcut(this, "eliminar", KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), this::eliminarLocalidadSeleccionadaBD);
    }

    // ========= UI pieces =========

    private JPanel buildHeader(String title, String subtitle) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(true);
        p.setBackground(Color.WHITE);
        JLabel a = new JLabel("   " + title);
        a.setFont(a.getFont().deriveFont(Font.BOLD, 18f));
        JLabel b = new JLabel("   " + subtitle);
        b.setForeground(Color.DARK_GRAY);
        p.add(a, BorderLayout.NORTH);
        p.add(b, BorderLayout.SOUTH);
        p.setBorder(new EmptyBorder(0,0,8,0));
        return p;
    }

    private JPanel buildToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout(8,8));
        toolbar.setOpaque(true);
        toolbar.setBackground(Color.WHITE);

        // Izquierda: estadio + búsqueda
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        left.setOpaque(false);
        left.add(new JLabel("Estadio:"));
        left.add(tEstadio);

        tBuscar.putClientProperty("JTextField.placeholderText", "Buscar por nombre de localidad...");
        styleInput(tBuscar);
        styleOutlined(tBtnBuscar);
        tBtnBuscar.setToolTipText("Buscar (Enter)");
        styleOutlined(tBtnRefrescar);
        tBtnRefrescar.setToolTipText("Refrescar tabla");

        left.add(new JLabel("Buscar:"));
        left.add(tBuscar);
        left.add(tBtnBuscar);
        left.add(tBtnRefrescar);

        // Derecha: acciones
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        right.setOpaque(false);

        tBtnNuevo.setToolTipText("Ctrl+N");
        tBtnEditar.setToolTipText("Ctrl+E");
        tBtnEliminar.setToolTipText("Supr");

        stylePrimary(tBtnNuevo);
        styleOutlined(tBtnEditar);
        styleOutlined(tBtnEliminar);

        right.add(tBtnNuevo);
        right.add(tBtnEditar);
        right.add(tBtnEliminar);

        toolbar.add(left, BorderLayout.WEST);
        toolbar.add(right, BorderLayout.EAST);
        return toolbar;
    }

    private JPanel createCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                new EmptyBorder(12,12,12,12)
        ));
        card.setOpaque(true);
        card.setBackground(Color.WHITE);
        return card;
    }

    private JPanel buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6,6,6,6);
        c.fill = GridBagConstraints.HORIZONTAL;

        int labelW = 140;
        int r=0;

        addRow(p, c, r++, rightLabel("Nombre localidad", labelW), lNombre);
        addRow(p, c, r++, rightLabel("Precio", labelW), lPrecio);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,8));
        actions.setOpaque(false);
        styleOutlined(lRefrescar);
        styleOutlined(lGuardarCambios);
        stylePrimary(lCrear);

        lRefrescar.setToolTipText("Recargar tabla");
        lGuardarCambios.setToolTipText("Aplicar cambios del formulario a la localidad seleccionada");
        lCrear.setToolTipText("Crear una nueva localidad en el estadio seleccionado");

        actions.add(lRefrescar);
        actions.add(lGuardarCambios);
        actions.add(lCrear);

        c.gridx=0; c.gridy=r; c.gridwidth=2; c.weightx=1; p.add(actions, c);
        return p;
    }

    private void configurarTabla() {
        DefaultTableModel modelo = new DefaultTableModel(
                new Object[]{"ID","Nombre","Precio"},0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
            @Override public Class<?> getColumnClass(int col) {
                return switch (col) {
                    case 0 -> Integer.class;
                    case 2 -> Double.class;
                    default -> String.class;
                };
            }
        };
        tblLocalidades.setModel(modelo);

        // Render y estilo
        tblLocalidades.setAutoCreateRowSorter(true);
        tblLocalidades.setRowHeight(30);
        tblLocalidades.setShowGrid(true);
        tblLocalidades.setGridColor(new Color(0xE5E7EB));
        tblLocalidades.setFillsViewportHeight(true);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        tblLocalidades.getColumnModel().getColumn(0).setCellRenderer(center);
    }

    // ========= Data =========

    private void cargarEstadiosCombo() {
        try {
            tEstadio.removeAllItems();
            JsonArray arr = api.listarEstadios(session);
            for (var e : arr) {
                JsonObject o = e.getAsJsonObject();
                Integer id = getAsIntSafe(o, "id_estadio", -1);
                String nombre  = getAsStringSafe(o, "nombre", "");
                if (id != null && id > 0) {
                    tEstadio.addItem(new EstadioItem(id, nombre));
                }
            }
            if (tEstadio.getItemCount() > 0) tEstadio.setSelectedIndex(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al cargar estadios: " + ex.getMessage());
        }
    }

    private Integer estadioActualId() {
        EstadioItem it = (EstadioItem) tEstadio.getSelectedItem();
        return it == null ? null : it.id;
    }

    private void cargarLocalidades() {
        try {
            DefaultTableModel m = (DefaultTableModel) tblLocalidades.getModel();
            m.setRowCount(0);
            Integer idEstadio = estadioActualId();

            JsonArray arr = api.listarLocalidades(session);
            for (var e : arr) {
                JsonObject o = e.getAsJsonObject();
                Integer idLoc = getAsIntSafe(o, "id_localidad", -1);
                String nombre = getAsStringSafe(o, "nombre", "");
                double precio = getAsDoubleSafe(o, "precio", 0.0);
                Integer idEst = getAsIntSafe(o, "id_estadio", -1);

                if (idEstadio == null || idEstadio <= 0 || idEst.equals(idEstadio)) {
                    m.addRow(new Object[]{idLoc, nombre, precio});
                }
            }
            if (m.getRowCount() > 0) {
                tblLocalidades.setRowSelectionInterval(0, 0);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al cargar localidades: " + ex.getMessage());
        }
    }

    private void pasarFilaAFormulario() {
        int row = tblLocalidades.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblLocalidades.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblLocalidades.getModel();

        lEditId = (Integer) m.getValueAt(modelRow, 0);
        lNombre.setText(String.valueOf(m.getValueAt(modelRow, 1)));
        lPrecio.setText(String.valueOf(m.getValueAt(modelRow, 2)));

        lNombre.requestFocusInWindow();
    }

    private void crearLocalidad() {
        if (!isAdmin) return;
        try {
            Integer idEstadio = estadioActualId();
            if (idEstadio == null || idEstadio <= 0) {
                JOptionPane.showMessageDialog(this, "Selecciona un estadio.");
                return;
            }

            String nombre = lNombre.getText().trim();
            String precioStr = lPrecio.getText().trim();
            if (nombre.isEmpty() || precioStr.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Completa nombre y precio.");
                return;
            }
            double precio;
            try { precio = Double.parseDouble(precioStr); }
            catch (Exception ex) { JOptionPane.showMessageDialog(this, "Precio inválido."); return; }

            var data = new HashMap<String,Object>();
            data.put("id_estadio", idEstadio);
            data.put("nombre", nombre);
            data.put("precio", precio);

            api.crearLocalidad(session, data);
            JOptionPane.showMessageDialog(this, "Localidad creada.");
            cargarLocalidades();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void guardarEdicionLocalidad() {
        if (!isAdmin) { JOptionPane.showMessageDialog(this, "Solo un administrador puede editar."); return; }
        if (lEditId == null) { JOptionPane.showMessageDialog(this, "Selecciona una localidad y presiona 'Editar'."); return; }

        try {
            Integer idEstadio = estadioActualId();
            String nombre = lNombre.getText().trim();
            String precioStr = lPrecio.getText().trim();
            if (nombre.isEmpty() || precioStr.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Completa nombre y precio.");
                return;
            }
            double precio;
            try { precio = Double.parseDouble(precioStr); }
            catch (Exception ex) { JOptionPane.showMessageDialog(this, "Precio inválido."); return; }

            var data = new HashMap<String,Object>();
            data.put("nombre", nombre);
            data.put("precio", precio);
            if (idEstadio != null && idEstadio > 0) data.put("id_estadio", idEstadio);

            api.actualizarLocalidad(session, lEditId, data);
            JOptionPane.showMessageDialog(this, "Localidad actualizada.");
            lEditId = null;
            cargarLocalidades();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void eliminarLocalidadSeleccionadaBD() {
        int row = tblLocalidades.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblLocalidades.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblLocalidades.getModel();
        Integer id = (Integer) m.getValueAt(modelRow, 0);
        if (id == null) { JOptionPane.showMessageDialog(this, "ID inválido."); return; }

        int ok = JOptionPane.showConfirmDialog(this,
                "¿Eliminar la localidad ID " + id + " de la base de datos?",
                "Confirmar eliminación", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;

        try {
            api.eliminarLocalidad(session, id);
            ((DefaultTableModel) tblLocalidades.getModel()).removeRow(modelRow);
            JOptionPane.showMessageDialog(this, "Localidad eliminada.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error eliminando: " + ex.getMessage());
        }
    }

    // ==== Filtro buscador (mismo patrón que Usuarios) ====
    private void aplicarFiltro() {
        @SuppressWarnings("unchecked")
        TableRowSorter<DefaultTableModel> sorter =
                (TableRowSorter<DefaultTableModel>) tblLocalidades.getRowSorter();
        if (sorter == null) {
            sorter = new TableRowSorter<>((DefaultTableModel) tblLocalidades.getModel());
            tblLocalidades.setRowSorter(sorter);
        }

        String q = tBuscar.getText().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }

        RowFilter<DefaultTableModel, Integer> rf = new RowFilter<DefaultTableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ?extends Integer> entry) {
                String nombre = entry.getStringValue(1).toLowerCase(Locale.ROOT);
                String precio = entry.getStringValue(2).toLowerCase(Locale.ROOT);
                return nombre.contains(q) || precio.contains(q);
            }
        };
        sorter.setRowFilter(rf);
    }

    // ========= helpers UI =========
    private JLabel rightLabel(String s, int w) {
        JLabel l = new JLabel(s, SwingConstants.RIGHT);
        l.setPreferredSize(new Dimension(w, l.getPreferredSize().height));
        return l;
    }
    private static void addRow(JPanel p, GridBagConstraints c, int r, JComponent left, JComponent right){
        c.gridx=0; c.gridy=r; c.weightx=0; c.gridwidth=1; p.add(left, c);
        c.gridx=1; c.gridy=r; c.weightx=1; c.gridwidth=1; p.add(right, c);
    }
    private void styleTable(JTable t) {
        t.setAutoCreateRowSorter(true);
        t.setRowHeight(30);
        t.setShowGrid(true);
        t.setGridColor(new Color(0xE5E7EB));
        t.setFillsViewportHeight(true);
    }
    private void stylePrimary(JComponent c) {
        c.setBackground(new Color(0x0EA5E9));
        c.setForeground(Color.WHITE);
        if (c instanceof JButton b) {
            b.setFocusPainted(false);
            b.setBorder(BorderFactory.createEmptyBorder(10,16,10,16));
            b.setOpaque(true);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
    }
    private void styleOutlined(JComponent c) {
        c.setBackground(Color.WHITE);
        c.setForeground(Color.DARK_GRAY);
        if (c instanceof JButton b) {
            b.setFocusPainted(false);
            b.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
            b.setOpaque(true);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
    }
    private void styleInput(JTextField f) {
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                new EmptyBorder(6,8,6,8)
        ));
    }

    private String getAsStringSafe(JsonObject o, String key, String def) {
        return (o != null && o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString() : def;
    }
    private int getAsIntSafe(JsonObject o, String key, int def) {
        try { return (o != null && o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsInt() : def; }
        catch(Exception e){ return def; }
    }
    private double getAsDoubleSafe(JsonObject o, String key, double def) {
        try { return (o != null && o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsDouble() : def; }
        catch(Exception e){ return def; }
    }

    private void bindShortcut(JComponent c, String name, KeyStroke ks, Runnable action) {
        c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        c.getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    // DocumentListener minimalista
    private interface SimpleDocumentListener extends javax.swing.event.DocumentListener {
        void update(javax.swing.event.DocumentEvent e);
        @Override default void insertUpdate(javax.swing.event.DocumentEvent e) { update(e); }
        @Override default void removeUpdate(javax.swing.event.DocumentEvent e) { update(e);}
        @Override default void changedUpdate(javax.swing.event.DocumentEvent e) { update(e);}
    }
}
