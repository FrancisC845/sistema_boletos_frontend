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
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import javax.swing.RowFilter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.Locale;

public class Panel_Usuarios extends JPanel {

    private final ApiClient api;
    private final AuthSession session;
    private final boolean isAdmin;

    // Tabla
    private final JTable tblUsuarios = new JTable();

    // Formulario (crear/editar)
    private final JTextField uUsuario = new JTextField(16);
    private final JTextField uNombre  = new JTextField(24);
    private final JPasswordField uPass = new JPasswordField(16);
    private final JComboBox<String> uRol    = new JComboBox<>(new String[]{"administrador","vendedor"});

    private final JButton uCrear = new JButton("Crear usuario");
    private final JButton uRefrescar = new JButton("Actualizar listado");
    private final JButton uGuardarCambios = new JButton("Guardar cambios");

    // Toolbar (búsqueda y acciones)
    private final JTextField tBuscar = new JTextField(24);
    private final JButton tBtnBuscar = new JButton("Buscar");
    private final JButton tBtnRefrescar = new JButton("Refrescar");

    // Edición
    private Integer uEditId = null;

    public Panel_Usuarios(ApiClient api, AuthSession session, boolean isAdmin) {
        this.api = api;
        this.session = session;
        this.isAdmin = isAdmin;

        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(12,12,12,12));
        setBackground(Color.WHITE);

        // Header
        JPanel header = buildHeader("Usuarios", "Gestión de cuentas y roles");
        add(header, BorderLayout.NORTH);

        // Toolbar
        JPanel toolbar = buildToolbar();

        // Card tabla
        JPanel cardTable = createCard();
        JScrollPane sp = new JScrollPane(tblUsuarios);
        styleTable(tblUsuarios);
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
        uCrear.addActionListener(e -> crearUsuario());
        uRefrescar.addActionListener(e -> cargarUsuarios());
        uGuardarCambios.addActionListener(e -> guardarEdicionUsuario());

        tBtnBuscar.addActionListener(e -> aplicarFiltro());
        tBtnRefrescar.addActionListener(e -> { tBuscar.setText(""); cargarUsuarios(); });
        tBuscar.getDocument().addDocumentListener(new SimpleDocumentListener() {
            @Override public void update(DocumentEvent e) { aplicarFiltro(); }
        });

        if (!isAdmin) {
            uCrear.setEnabled(false);
            uGuardarCambios.setEnabled(false);
            uPass.setEnabled(false);
            uRol.setEnabled(false);
            uCrear.setToolTipText("Solo un administrador puede crear.");
            uGuardarCambios.setToolTipText("Solo un administrador puede editar.");
        }

        configurarTabla();
        cargarUsuarios();

        // Atajos
        bindShortcut(this, "nuevo", KeyStroke.getKeyStroke(KeyEvent.VK_N, KeyEvent.CTRL_DOWN_MASK), () -> uCrear.doClick());
        bindShortcut(this, "editar", KeyStroke.getKeyStroke(KeyEvent.VK_E, KeyEvent.CTRL_DOWN_MASK), this::pasarFilaAFormulario);
        bindShortcut(this, "eliminar", KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), this::eliminarUsuarioSeleccionadoBD);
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

        // Izquierda: búsqueda
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        left.setOpaque(false);
        tBuscar.putClientProperty("JTextField.placeholderText", "Buscar por usuario, nombre o rol...");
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

        JButton btnNuevo = new JButton("➕ Nuevo");
        JButton btnEditar = new JButton("✏️ Editar");
        JButton btnEliminar = new JButton("🗑️ Eliminar");

        btnNuevo.setToolTipText("Ctrl+N");
        btnEditar.setToolTipText("Ctrl+E");
        btnEliminar.setToolTipText("Supr");

        stylePrimary(btnNuevo);
        styleOutlined(btnEditar);
        styleOutlined(btnEliminar);

        btnNuevo.addActionListener(e -> {
            uEditId = null;
            uUsuario.setText("");
            uNombre.setText("");
            uPass.setText("");
            uRol.setSelectedIndex(1);     // por defecto vendedor
            uUsuario.requestFocusInWindow();
        });
        btnEditar.addActionListener(e -> pasarFilaAFormulario());
        btnEliminar.addActionListener(e -> eliminarUsuarioSeleccionadoBD());

        right.add(btnNuevo);
        right.add(btnEditar);
        right.add(btnEliminar);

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

        addRow(p, c, r++, rightLabel("Usuario", labelW), uUsuario);
        addRow(p, c, r++, rightLabel("Nombre completo", labelW), uNombre);
        addRow(p, c, r++, rightLabel("Contraseña", labelW), uPass);
        addRow(p, c, r++, rightLabel("Rol", labelW), uRol);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,8));
        actions.setOpaque(false);
        styleOutlined(uRefrescar);
        styleOutlined(uGuardarCambios);
        stylePrimary(uCrear);

        uRefrescar.setToolTipText("Recargar tabla");
        uGuardarCambios.setToolTipText("Aplicar cambios del formulario al usuario seleccionado");
        uCrear.setToolTipText("Crear un nuevo usuario");

        actions.add(uRefrescar);
        actions.add(uGuardarCambios);
        actions.add(uCrear);

        c.gridx=0; c.gridy=r; c.gridwidth=2; c.weightx=1; p.add(actions, c);
        return p;
    }

    private void configurarTabla() {
        DefaultTableModel modelo = new DefaultTableModel(
                new Object[]{"ID","Usuario","Nombre","Rol"},0) {
            @Override public boolean isCellEditable(int row, int col) { return isAdmin && (col == 3); }
            @Override public Class<?> getColumnClass(int col) { return String.class; }
        };
        tblUsuarios.setModel(modelo);

        // Editor combo en tabla para Rol
        TableColumn colRol = tblUsuarios.getColumnModel().getColumn(3);
        colRol.setCellEditor(new DefaultCellEditor(new JComboBox<>(new String[]{"administrador","vendedor"})));

        // Render y estilo
        tblUsuarios.setAutoCreateRowSorter(true);
        tblUsuarios.setRowHeight(30);
        tblUsuarios.setShowGrid(true);
        tblUsuarios.setGridColor(new Color(0xE5E7EB));
        tblUsuarios.setFillsViewportHeight(true);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        tblUsuarios.getColumnModel().getColumn(0).setCellRenderer(center);
    }

    // ========= Data =========

    private void cargarUsuarios() {
        try {
            DefaultTableModel m = (DefaultTableModel) tblUsuarios.getModel();
            m.setRowCount(0);
            JsonArray arr = api.listarUsuarios(session);
            for (var e : arr) {
                JsonObject o = e.getAsJsonObject();
                Integer id = getAsIntSafe(o, "id_usuario", -1);
                String usuario = getAsStringSafe(o, "nombre_usuario", "");
                String nombre  = getAsStringSafe(o, "nombre_completo", "");
                String rol     = getAsStringSafe(o, "rol", "vendedor").toLowerCase(Locale.ROOT);
                m.addRow(new Object[]{id, usuario, nombre, rol});
            }
            if (m.getRowCount() > 0) {
                tblUsuarios.setRowSelectionInterval(0, 0);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al cargar usuarios: " + ex.getMessage());
        }
    }

    private void pasarFilaAFormulario() {
        int row = tblUsuarios.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblUsuarios.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblUsuarios.getModel();

        uEditId = (Integer) m.getValueAt(modelRow, 0);
        uUsuario.setText(String.valueOf(m.getValueAt(modelRow, 1)));
        uNombre.setText(String.valueOf(m.getValueAt(modelRow, 2)));
        try { uRol.setSelectedItem(String.valueOf(m.getValueAt(modelRow, 3)).toLowerCase(Locale.ROOT)); } catch (Exception ignore) {}

        uUsuario.requestFocusInWindow();
    }

    private void crearUsuario() {
        if (!isAdmin) return;
        try {
            var data = new HashMap<String,Object>();
            data.put("nombre_usuario", uUsuario.getText().trim());
            data.put("nombre_completo", uNombre.getText().trim());
            data.put("rol", uRol.getSelectedItem().toString().toLowerCase(Locale.ROOT));

            String pass = new String(uPass.getPassword());
            if (!pass.isEmpty()) data.put("contrasena", pass);

            api.crearUsuario(session, data);
            JOptionPane.showMessageDialog(this, "Usuario creado.");
            cargarUsuarios();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void guardarEdicionUsuario() {
        if (!isAdmin) { JOptionPane.showMessageDialog(this, "Solo un administrador puede editar."); return; }
        if (uEditId == null) { JOptionPane.showMessageDialog(this, "Selecciona un usuario y presiona 'Editar'."); return; }

        try {
            var data = new HashMap<String,Object>();
            data.put("nombre_usuario", uUsuario.getText().trim());
            data.put("nombre_completo", uNombre.getText().trim());
            data.put("rol", uRol.getSelectedItem().toString().toLowerCase(Locale.ROOT));

            String pass = new String(uPass.getPassword());
            if (!pass.isEmpty()) data.put("contrasena", pass); // opcional

            api.actualizarUsuario(session, uEditId, data);
            JOptionPane.showMessageDialog(this, "Usuario actualizado.");
            uEditId = null;
            cargarUsuarios();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void eliminarUsuarioSeleccionadoBD() {
        int row = tblUsuarios.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblUsuarios.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblUsuarios.getModel();
        Integer id = (Integer) m.getValueAt(modelRow, 0);
        if (id == null) { JOptionPane.showMessageDialog(this, "ID inválido."); return; }

        int ok = JOptionPane.showConfirmDialog(this,
                "¿Eliminar el usuario ID " + id + " de la base de datos?",
                "Confirmar eliminación", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;

        try {
            api.eliminarUsuario(session, id);
            ((DefaultTableModel) tblUsuarios.getModel()).removeRow(modelRow);
            JOptionPane.showMessageDialog(this, "Usuario eliminado.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error eliminando: " + ex.getMessage());
        }
    }

    // ==== Filtro buscador (Java 17) ====
    private void aplicarFiltro() {
        @SuppressWarnings("unchecked")
        TableRowSorter<DefaultTableModel> sorter =
                (TableRowSorter<DefaultTableModel>) tblUsuarios.getRowSorter();
        if (sorter == null) {
            sorter = new TableRowSorter<>((DefaultTableModel) tblUsuarios.getModel());
            tblUsuarios.setRowSorter(sorter);
        }

        String q = tBuscar.getText().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }

        RowFilter<DefaultTableModel, Integer> rf = new RowFilter<DefaultTableModel, Integer>() {
            @Override
            public boolean include(RowFilter.Entry<? extends DefaultTableModel, ?extends Integer> entry) {
                String usuario = entry.getStringValue(1).toLowerCase(Locale.ROOT);
                String nombre  = entry.getStringValue(2).toLowerCase(Locale.ROOT);
                String rol     = entry.getStringValue(3).toLowerCase(Locale.ROOT);
                return usuario.contains(q) || nombre.contains(q) || rol.contains(q);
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
