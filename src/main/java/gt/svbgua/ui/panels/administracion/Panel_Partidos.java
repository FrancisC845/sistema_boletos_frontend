package gt.svbgua.ui.panels.administracion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;
import com.toedter.calendar.JDateChooser;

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
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

public class Panel_Partidos extends JPanel {

    private final ApiClient api;
    private final AuthSession session;
    private final boolean isAdmin;

    // Tabla
    private final JTable tblPartidos = new JTable();

    // ===== Estadio tipado para el combo (muestra nombre, guarda id) =====
    private static class EstadioItem {
        final int id;
        final String nombre;
        EstadioItem(int id, String nombre) { this.id = id; this.nombre = nombre; }
        @Override public String toString() { return nombre; }
    }

    // Formulario (crear/editar)
    private final JTextField pLocal = new JTextField(12);
    private final JTextField pVisita = new JTextField(12);
    private final JDateChooser pFecha = new JDateChooser();
    private final JComboBox<String> pHora = new JComboBox<>();
    private final JComboBox<String> pMinuto = new JComboBox<>();
    private final JComboBox<EstadioItem> pEstadio = new JComboBox<>();
    private final JComboBox<String> pEstado = new JComboBox<>(new String[]{"PROGRAMADO", "ACTIVO", "FINALIZADO"});

    private final JButton pCrear = new JButton("Crear partido");
    private final JButton pRefrescar = new JButton("Actualizar listado");

    // Edición
    private Integer pEditId = null;
    private final JButton pGuardarCambios = new JButton("Guardar cambios");

    // Buscador/toolbar tabla
    private final JTextField tBuscar = new JTextField(24);
    private final JButton tBtnBuscar = new JButton("Buscar");
    private final JButton tBtnRefrescar = new JButton("Refrescar");

    // Guardar estado (solo seleccionado)
    private final JButton tBtnGuardarEstado = new JButton("Guardar estado");

    private final HashMap<Integer, String> mapEstadios = new HashMap<>();

    public Panel_Partidos(ApiClient api, AuthSession session, boolean isAdmin) {
        this.api = api;
        this.session = session;
        this.isAdmin = isAdmin;

        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(12,12,12,12));
        setBackground(Color.WHITE);

        // Header
        JPanel header = buildHeader("Partidos", "Programación y estado de encuentros");
        add(header, BorderLayout.NORTH);

        // Toolbar
        JPanel toolbar = buildToolbar();

        // Card tabla (izquierda)
        JPanel cardTable = createCard();
        JScrollPane sp = new JScrollPane(tblPartidos);
        styleTable(tblPartidos);
        cardTable.add(toolbar, BorderLayout.NORTH);
        cardTable.add(sp, BorderLayout.CENTER);

        // Card formulario (derecha)
        JPanel cardForm = createCard();
        cardForm.add(buildForm(), BorderLayout.CENTER);

        // Split
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, cardTable, cardForm);
        split.setResizeWeight(0.65);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        // Listeners (acciones)
        pCrear.addActionListener(e -> crearPartido());
        pRefrescar.addActionListener(e -> cargarPartidos());
        pGuardarCambios.addActionListener(e -> guardarEdicionPartido());

        // Buscar (botón + en vivo)
        tBtnBuscar.addActionListener(e -> aplicarFiltro());
        tBtnRefrescar.addActionListener(e -> {
            tBuscar.setText("");
            cargarPartidos();
        });
        tBuscar.getDocument().addDocumentListener(new SimpleDocumentListener() {
            @Override public void update(DocumentEvent e) { aplicarFiltro(); }
        });

        // Guardar estado seleccionado
        tBtnGuardarEstado.addActionListener(e -> guardarEstadoSeleccionado());

        // Roles
        if (!isAdmin) {
            pCrear.setEnabled(false);
            pCrear.setToolTipText("Solo un administrador puede crear.");
            pGuardarCambios.setEnabled(false);
            pGuardarCambios.setToolTipText("Solo un administrador puede editar.");
            tBtnGuardarEstado.setEnabled(false);
            tBtnGuardarEstado.setToolTipText("Solo un administrador puede cambiar el estado.");
        }

        // Inicializar combos de hora/minuto
        for (int h=0; h<24; h++) pHora.addItem(String.format("%02d", h));
        for (int m=0; m<60; m+=5) pMinuto.addItem(String.format("%02d", m));

        configurarTabla();
        cargarEstadios();
        cargarPartidos();

        // Atajos de teclado globales
        bindShortcut(this, "nuevo", KeyStroke.getKeyStroke(KeyEvent.VK_N, KeyEvent.CTRL_DOWN_MASK), () -> pCrear.doClick());
        bindShortcut(this, "editar", KeyStroke.getKeyStroke(KeyEvent.VK_E, KeyEvent.CTRL_DOWN_MASK), this::pasarFilaAFormulario);
        bindShortcut(this, "eliminar", KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), this::eliminarPartidoSeleccionadoBD);
        bindShortcut(this, "guardarEstado", KeyStroke.getKeyStroke(KeyEvent.VK_S, KeyEvent.CTRL_DOWN_MASK), () -> tBtnGuardarEstado.doClick());
    }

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

        // Grupo de búsqueda (izquierda)
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        left.setOpaque(false);
        tBuscar.putClientProperty("JTextField.placeholderText", "Buscar por equipo local o visitante...");
        styleInput(tBuscar);
        styleOutlined(tBtnBuscar);
        tBtnBuscar.setToolTipText("Buscar (Enter)");
        styleOutlined(tBtnRefrescar);
        tBtnRefrescar.setToolTipText("Refrescar tabla");
        left.add(new JLabel("Buscar:"));
        left.add(tBuscar);
        left.add(tBtnBuscar);
        left.add(tBtnRefrescar);

        // Grupo de acciones (derecha) – botones grandes e intuitivos
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        right.setOpaque(false);

        JButton btnNuevo = new JButton("➕ Nuevo");
        JButton btnEditar = new JButton("✏️ Editar");
        JButton btnEliminar = new JButton("🗑️ Eliminar");
        JButton btnGuardarEstado = tBtnGuardarEstado;
        btnNuevo.setToolTipText("Ctrl+N");
        btnEditar.setToolTipText("Ctrl+E");
        btnEliminar.setToolTipText("Supr");
        btnGuardarEstado.setToolTipText("Guardar el estado del partido seleccionado (Ctrl+S)");

        stylePrimary(btnNuevo);
        styleOutlined(btnEditar);
        styleOutlined(btnEliminar);
        stylePrimary(btnGuardarEstado);

        right.add(btnNuevo);
        right.add(btnEditar);
        right.add(btnEliminar);
        right.add(btnGuardarEstado);

        // Acciones
        btnNuevo.addActionListener(e -> {
            pEditId = null;
            pLocal.setText("");
            pVisita.setText("");
            pFecha.setDate(null);
            pEstado.setSelectedIndex(0);
            if (pEstadio.getItemCount() > 0) pEstadio.setSelectedIndex(0);
            pLocal.requestFocusInWindow();
        });
        btnEditar.addActionListener(e -> pasarFilaAFormulario());
        btnEliminar.addActionListener(e -> eliminarPartidoSeleccionadoBD());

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

        int labelW = 120;
        int r=0;

        addRow(p, c, r++, rightLabel("Equipo local", labelW), pLocal);
        addRow(p, c, r++, rightLabel("Visitante", labelW), pVisita);

        pFecha.setDateFormatString("yyyy-MM-dd");
        JPanel fechaHora = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));
        fechaHora.setOpaque(false);
        fechaHora.add(pFecha);
        fechaHora.add(new JLabel("Hora:"));
        fechaHora.add(pHora);
        fechaHora.add(new JLabel(":"));
        fechaHora.add(pMinuto);
        addRow(p, c, r++, rightLabel("Fecha/Hora", labelW), fechaHora);

        addRow(p, c, r++, rightLabel("Estadio", labelW), pEstadio);
        addRow(p, c, r++, rightLabel("Estado", labelW), pEstado);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,8));
        actions.setOpaque(false);
        styleOutlined(pRefrescar);
        styleOutlined(pGuardarCambios);
        stylePrimary(pCrear);

        pRefrescar.setToolTipText("Recargar tabla");
        pGuardarCambios.setToolTipText("Aplicar cambios del formulario al partido seleccionado");
        pCrear.setToolTipText("Crear un nuevo partido");

        actions.add(pRefrescar);
        actions.add(pGuardarCambios);
        actions.add(pCrear);

        c.gridx=0; c.gridy=r; c.gridwidth=2; c.weightx=1; p.add(actions, c);
        return p;
    }

    private void configurarTabla() {
        // Sin columna "Actualizar"
        DefaultTableModel modelo = new DefaultTableModel(
                new Object[]{"ID","Local","Visitante","Fecha","Estadio","Estado"},0) {
            @Override public boolean isCellEditable(int row, int col) { return isAdmin && col == 5; } // solo Estado (admin)
            @Override public Class<?> getColumnClass(int col) { return String.class; }
        };
        tblPartidos.setModel(modelo);

        // Editor del ComboBox para “Estado”
        TableColumn colEstado = tblPartidos.getColumnModel().getColumn(5);
        JComboBox<String> comboEstado = new JComboBox<>(new String[]{"PROGRAMADO", "ACTIVO", "FINALIZADO"});
        colEstado.setCellEditor(new DefaultCellEditor(comboEstado));

        // Renderer general
        tblPartidos.setAutoCreateRowSorter(true);
        tblPartidos.setRowHeight(30);
        tblPartidos.setShowGrid(true);
        tblPartidos.setGridColor(new Color(0xE5E7EB));
        tblPartidos.setFillsViewportHeight(true);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        tblPartidos.getColumnModel().getColumn(0).setCellRenderer(center);
    }

    private void cargarEstadios() {
        try {
            mapEstadios.clear();
            pEstadio.removeAllItems();
            JsonArray arr = api.listarEstadios(session);
            for (var e : arr) {
                JsonObject o = e.getAsJsonObject();
                int id = getAsIntSafe(o, "id_estadio", -1);
                String nombre = getAsStringSafe(o, "nombre", "");
                if (id != -1) {
                    mapEstadios.put(id, nombre);
                    pEstadio.addItem(new EstadioItem(id, nombre)); // combo tipado
                }
            }
            if (pEstadio.getItemCount() > 0) pEstadio.setSelectedIndex(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al cargar estadios: " + ex.getMessage());
        }
    }

    private void cargarPartidos() {
        try {
            DefaultTableModel m = (DefaultTableModel) tblPartidos.getModel();
            m.setRowCount(0);
            SimpleDateFormat formatoSalida = new SimpleDateFormat("dd/MM/yyyy hh:mm a");
            for (var el : api.listarPartidos(session)) {
                JsonObject o = el.getAsJsonObject();
                int id = getAsIntSafe(o,"id_partido",-1);
                String local = getAsStringSafe(o,"equipo_local","");
                String visita = getAsStringSafe(o,"equipo_visitante","");
                String fechaStr = getAsStringSafe(o,"fecha_partido","");
                String fechaVisual = fechaStr;
                try {
                    if (!fechaStr.isEmpty() && fechaStr.contains("T")) {
                        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX");
                        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
                        Date f = iso.parse(fechaStr);
                        fechaVisual = formatoSalida.format(f);
                    }
                } catch (Exception ignore) {}

                // Nombre del estadio:
                String estadio = getAsStringSafe(o,"estadio","");
                if (estadio == null || estadio.isEmpty()) {
                    int idEst = getAsIntSafe(o, "id_estadio", -1);
                    if (idEst != -1) {
                        estadio = mapEstadios.getOrDefault(idEst, "");
                    }
                }

                String estado = getAsStringSafe(o,"estado","").toUpperCase(Locale.ROOT);
                m.addRow(new Object[]{id, local, visita, fechaVisual, estadio, estado});
            }

            if (m.getRowCount() > 0) {
                tblPartidos.setRowSelectionInterval(0, 0);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,"Error al cargar partidos: " + ex.getMessage());
        }
    }

    private void pasarFilaAFormulario() {
        int row = tblPartidos.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblPartidos.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblPartidos.getModel();

        // ID a editar
        pEditId = (Integer) m.getValueAt(modelRow, 0);

        // Campos
        pLocal.setText(String.valueOf(m.getValueAt(modelRow, 1)));
        pVisita.setText(String.valueOf(m.getValueAt(modelRow, 2)));

        // Estadio por NOMBRE: buscar en combo y seleccionar
        String estadioNombre = String.valueOf(m.getValueAt(modelRow, 4));
        if (estadioNombre != null && !estadioNombre.isEmpty()) {
            for (int i=0; i<pEstadio.getItemCount(); i++) {
                EstadioItem it = pEstadio.getItemAt(i);
                if (it != null && estadioNombre.equalsIgnoreCase(it.nombre)) {
                    pEstadio.setSelectedIndex(i);
                    break;
                }
            }
        }

        try {
            String estado = String.valueOf(m.getValueAt(modelRow, 5)).toUpperCase(Locale.ROOT);
            pEstado.setSelectedItem(estado);
        } catch (Exception ignore) {}

        pLocal.requestFocusInWindow();
    }

    private void crearPartido() {
        if (!isAdmin) return;
        try {
            var data = new HashMap<String,Object>();
            data.put("equipo_local", pLocal.getText().trim());
            data.put("equipo_visitante", pVisita.getText().trim());

            Date fechaSel = pFecha.getDate();
            if (fechaSel == null) { JOptionPane.showMessageDialog(this, "Seleccione fecha."); return; }

            Calendar cal = Calendar.getInstance();
            cal.setTime(fechaSel);
            cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt((String)pHora.getSelectedItem()));
            cal.set(Calendar.MINUTE, Integer.parseInt((String)pMinuto.getSelectedItem()));
            cal.set(Calendar.SECOND,0); cal.set(Calendar.MILLISECOND,0);

            Date fecha = cal.getTime();
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX");
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            data.put("fecha_partido", iso.format(fecha));

            EstadioItem sel = (EstadioItem) pEstadio.getSelectedItem();
            if (sel == null) { JOptionPane.showMessageDialog(this, "Seleccione estadio."); return; }
            data.put("id_estadio", sel.id);
            data.put("estadio", sel.nombre);

            data.put("estado", pEstado.getSelectedItem().toString().toLowerCase(Locale.ROOT));

            api.crearPartido(session, data);
            JOptionPane.showMessageDialog(this,"Partido creado correctamente.");
            cargarPartidos();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void guardarEdicionPartido() {
        if (!isAdmin) {
            JOptionPane.showMessageDialog(this, "Solo un administrador puede editar.");
            return;
        }
        if (pEditId == null) {
            JOptionPane.showMessageDialog(this, "Primero selecciona un partido y presiona 'Editar'.");
            return;
        }
        try {
            var data = new HashMap<String,Object>();
            data.put("equipo_local", pLocal.getText().trim());
            data.put("equipo_visitante", pVisita.getText().trim());

            Date fechaSel = pFecha.getDate();
            if (fechaSel != null) {
                Calendar cal = Calendar.getInstance();
                cal.setTime(fechaSel);
                cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt((String)pHora.getSelectedItem()));
                cal.set(Calendar.MINUTE, Integer.parseInt((String)pMinuto.getSelectedItem()));
                cal.set(Calendar.SECOND,0); cal.set(Calendar.MILLISECOND,0);
                Date fecha = cal.getTime();
                SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX");
                iso.setTimeZone(TimeZone.getTimeZone("UTC"));
                data.put("fecha_partido", iso.format(fecha));
            }

            EstadioItem sel = (EstadioItem) pEstadio.getSelectedItem();
            if (sel != null) {
                data.put("id_estadio", sel.id);
                data.put("estadio", sel.nombre);
            }

            data.put("estado", pEstado.getSelectedItem().toString().toLowerCase(Locale.ROOT));

            api.actualizarPartido(session, pEditId, data);
            JOptionPane.showMessageDialog(this, "Partido actualizado correctamente.");

            pEditId = null;
            cargarPartidos();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void eliminarPartidoSeleccionadoBD() {
        int row = tblPartidos.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblPartidos.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblPartidos.getModel();
        Integer id = (Integer) m.getValueAt(modelRow, 0);
        if (id == null) { JOptionPane.showMessageDialog(this, "ID inválido."); return; }

        int ok = JOptionPane.showConfirmDialog(this,
                "¿Eliminar el partido ID " + id + " de la base de datos?",
                "Confirmar eliminación", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;

        try {
            api.eliminarPartido(session, id);
            ((DefaultTableModel) tblPartidos.getModel()).removeRow(modelRow);
            JOptionPane.showMessageDialog(this, "Partido eliminado.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error eliminando: " + ex.getMessage());
        }
    }

    // Guarda el estado (columna 5) del partido actualmente seleccionado
    private void guardarEstadoSeleccionado() {
        if (!isAdmin) return;
        int row = tblPartidos.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecciona una fila."); return; }
        int modelRow = tblPartidos.convertRowIndexToModel(row);
        DefaultTableModel m = (DefaultTableModel) tblPartidos.getModel();

        int id = (int) m.getValueAt(modelRow, 0);
        String estado = String.valueOf(m.getValueAt(modelRow, 5)).toLowerCase(Locale.ROOT);

        try {
            var data = new HashMap<String,Object>();
            data.put("estado", estado);
            api.actualizarPartido(session, id, data);
            JOptionPane.showMessageDialog(this, "Estado actualizado.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error actualizando estado: " + ex.getMessage());
        }
    }

    // ==== RowFilter fuertemente tipado (Java 17) ====
    private void aplicarFiltro() {
        @SuppressWarnings("unchecked")
        TableRowSorter<DefaultTableModel> sorter =
                (TableRowSorter<DefaultTableModel>) tblPartidos.getRowSorter();
        if (sorter == null) {
            sorter = new TableRowSorter<>((DefaultTableModel) tblPartidos.getModel());
            tblPartidos.setRowSorter(sorter);
        }

        String q = tBuscar.getText().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }

        RowFilter<DefaultTableModel, Integer> rf = new RowFilter<DefaultTableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                String local = entry.getStringValue(1).toLowerCase(Locale.ROOT);
                String visita = entry.getStringValue(2).toLowerCase(Locale.ROOT);
                return local.contains(q) || visita.contains(q);
            }
        };
        sorter.setRowFilter(rf);
    }

    // ===== util UI =====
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

    // ===== utils datos =====
    private String getAsStringSafe(JsonObject o, String key, String def) {
        return (o != null && o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString() : def;
    }
    private int getAsIntSafe(JsonObject o, String key, int def) {
        try { return (o != null && o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsInt() : def; }
        catch(Exception e){ return def; }
    }

    // Atajos de teclado util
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
