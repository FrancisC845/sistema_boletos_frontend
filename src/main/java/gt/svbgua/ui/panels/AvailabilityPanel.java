package gt.svbgua.ui.panels;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

public class AvailabilityPanel extends JPanel {

    private final ApiClient api;
    private final AuthSession session;

    // Encabezado (
    private final JLabel lblFecha = new JLabel("Fecha: ");
    private final JLabel lblEstadio = new JLabel("Estadio: ");
    private final JComboBox<Item> cmbPartido = new JComboBox<>();

    // Buscador
    private final JTextField txtBuscar = new JTextField(22);
    private final JButton btnLimpiar = new JButton("Limpiar");

    // --- TABLA LOCALIDADES ---
    private JTable tablaLocalidades;
    private DefaultTableModel modeloLocalidades;
    private TableRowSorter<DefaultTableModel> sorter;

    // --- CONTROLES EDICIÓN (Total / Disponible) ---
    private final JSpinner spTotal = new JSpinner(new SpinnerNumberModel(0, 0, 100000, 1));
    private final JSpinner spDisponible = new JSpinner(new SpinnerNumberModel(0, 0, 100000, 1));
    private final JButton btnAplicar = new JButton("Aplicar cambios");

    // Acciones
    private final JButton btnConsultar = new JButton("Consultar");
    private final JButton btnRefrescar = new JButton("Refrescar");
    private final JButton btnGuardar = new JButton("Guardar todo");

    // Estado
    private final JLabel lblEstado = new JLabel(" ");

    //estado
    private final Map<Integer, LocalidadRow> cacheLocalidades = new LinkedHashMap<>();
    private Integer idEstadioActual = null;
    private Integer idPartidoActual = null;

    private static final DecimalFormat DF = new DecimalFormat("#,##0");

    public AvailabilityPanel(ApiClient api, AuthSession session) {
        super(new BorderLayout(10, 10));
        this.api = api;
        this.session = session;

        // ===== Paleta clara =====
        setBackground(Color.WHITE);
        lblFecha.setForeground(Color.DARK_GRAY);
        lblEstadio.setForeground(Color.DARK_GRAY);

        // Combo Partido: blanco/oscuro
        cmbPartido.setForeground(Color.DARK_GRAY);
        cmbPartido.setBackground(Color.WHITE);
        cmbPartido.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                label.setForeground(Color.DARK_GRAY);
                label.setBackground(isSelected ? new Color(0xE9EDF5) : Color.WHITE);
                return label;
            }
        });

        // Header (título/controles)
        JPanel headerContainer = buildHeader();
        headerContainer.setBackground(Color.WHITE);

        // Search 
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        searchPanel.setBackground(Color.WHITE);
        JLabel lblBuscar = labelDark("Buscar localidad o id: ");
        searchPanel.add(lblBuscar);
        searchPanel.add(txtBuscar);
        searchPanel.add(btnLimpiar);

        JPanel actionsTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionsTop.setBackground(Color.WHITE);
        styleOutlined(btnConsultar);
        styleOutlined(btnRefrescar);
        stylePrimary(btnGuardar);
        actionsTop.add(btnConsultar);
        actionsTop.add(btnRefrescar);
        actionsTop.add(btnGuardar);

        JPanel controlsTop = new JPanel(new BorderLayout());
        controlsTop.setOpaque(false);
        controlsTop.add(searchPanel, BorderLayout.WEST);
        controlsTop.add(actionsTop, BorderLayout.EAST);

        JPanel north = new JPanel(new BorderLayout(0, 8));
        north.setOpaque(false);
        north.add(headerContainer, BorderLayout.CENTER);
        north.add(controlsTop, BorderLayout.SOUTH);

        add(north, BorderLayout.NORTH);

        // Tabla
        modeloLocalidades = new DefaultTableModel(new Object[]{
                "Localidad", "Total", "Disponible", "Precio (Q)", "id_localidad", "id_estadio"
        }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };

        tablaLocalidades = new JTable(modeloLocalidades);
        tablaLocalidades.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        tablaLocalidades.setForeground(Color.DARK_GRAY);
        tablaLocalidades.setBackground(Color.WHITE);
        tablaLocalidades.setGridColor(Color.GRAY);
        tablaLocalidades.setRowHeight(25);
        tablaLocalidades.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 15));
        tablaLocalidades.getTableHeader().setBackground(Color.WHITE);
        tablaLocalidades.getTableHeader().setForeground(Color.DARK_GRAY);

        // RowSorter para permitir filtrado/búsqueda
        sorter = new TableRowSorter<>(modeloLocalidades);
        tablaLocalidades.setRowSorter(sorter);

        // Ocultar columnas de ids
        hideColumn(4);
        hideColumn(5);

        JScrollPane scroll = new JScrollPane(tablaLocalidades);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                "Localidades del Estadio",
                0, 0,
                new Font("Segoe UI", Font.BOLD, 16),
                Color.DARK_GRAY
        ));

        add(scroll, BorderLayout.CENTER);

        // Panel inferior (edición de total/disponible)
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Color.WHITE);

        JPanel ed = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        ed.setOpaque(false);
        ed.add(labelDark("Total:"));
        styleSpinner(spTotal);
        ed.add(spTotal);
        ed.add(labelDark("Disponible:"));
        styleSpinner(spDisponible);
        ed.add(spDisponible);
        stylePrimary(btnAplicar);
        ed.add(btnAplicar);

        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        statusPanel.setOpaque(false);
        lblEstado.setForeground(Color.DARK_GRAY);
        statusPanel.add(lblEstado);

        bottom.add(ed, BorderLayout.WEST);
        bottom.add(statusPanel, BorderLayout.EAST);

        add(bottom, BorderLayout.SOUTH);

        // Eventos
        tablaLocalidades.getSelectionModel().addListSelectionListener(this::onRowSelected);

        btnAplicar.addActionListener(e -> aplicarCambiosSeleccion());
        btnConsultar.addActionListener(e -> cargarDisponibilidadPorPartido());
        btnRefrescar.addActionListener(e -> {
            if (idPartidoActual != null) {
                cargarDisponibilidadPorPartido();
            }
        });

        // Buscador 
        txtBuscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        btnLimpiar.addActionListener(e -> {
            txtBuscar.setText("");
            applyFilter();
            if (tablaLocalidades.getRowCount() > 0) {
                tablaLocalidades.setRowSelectionInterval(0, 0);
            }
        });

        // Cargar partidos al iniciar
        cargarPartidosInicial();
    }

    private JPanel buildHeader() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(true);
        p.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 6, 2, 6);
        gbc.gridx = 0; gbc.gridy = 0; gbc.anchor = GridBagConstraints.WEST;

        p.add(labelDark("Partido:"), gbc);
        gbc.gridx++;
        cmbPartido.setPreferredSize(new Dimension(380, 28));
        p.add(cmbPartido, gbc);

        gbc.gridx = 0; gbc.gridy++;
        p.add(labelDark("Fecha:"), gbc);
        gbc.gridx++;
        p.add(lblFecha, gbc);

        gbc.gridx = 0; gbc.gridy++;
        p.add(labelDark("Estadio:"), gbc);
        gbc.gridx++;
        p.add(lblEstadio, gbc);

        return p;
    }

    private void hideColumn(int modelIndex) {
        var col = tablaLocalidades.getColumnModel().getColumn(modelIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void onRowSelected(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        int viewRow = tablaLocalidades.getSelectedRow();
        if (viewRow < 0) return;
        int modelRow = tablaLocalidades.convertRowIndexToModel(viewRow);

        int total = (int) modeloLocalidades.getValueAt(modelRow, 1);
        int disp = (int) modeloLocalidades.getValueAt(modelRow, 2);
        spTotal.setValue(total);
        spDisponible.setValue(disp);
    }

    private void applyFilter() {
        String q = txtBuscar.getText().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }
        sorter.setRowFilter(new RowFilter<DefaultTableModel, Integer>() {
            @Override
            public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                String nombre = String.valueOf(entry.getValue(0)).toLowerCase(Locale.ROOT);
                String id = String.valueOf(entry.getValue(4)).toLowerCase(Locale.ROOT); // id_localidad oculta
                return nombre.contains(q) || id.contains(q);
            }
        });
    }

    private void aplicarCambiosSeleccion() {
        int viewRow = tablaLocalidades.getSelectedRow();
        if (viewRow < 0) {
            setEstado("Selecciona una localidad para aplicar cambios.");
            return;
        }
        int modelRow = tablaLocalidades.convertRowIndexToModel(viewRow);

        int total = (int) spTotal.getValue();
        int disp = (int) spDisponible.getValue();
        if (disp > total) {
            setEstado("Disponible no puede ser mayor que Total.");
            return;
        }

        int idLoc = (int) modeloLocalidades.getValueAt(modelRow, 4);
        LocalidadRow row = cacheLocalidades.get(idLoc);
        if (row != null) {
            row.total = total;
            row.disponible = disp;
            modeloLocalidades.setValueAt(total, modelRow, 1);
            modeloLocalidades.setValueAt(disp, modelRow, 2);
            setEstado("Cambios en memoria listos. Presiona 'Guardar todo' para enviar.");
        }
    }

    private void setEstado(String s) {
        lblEstado.setText(s);
    }

    private void cargarPartidosInicial() {
        try {
            JsonArray arr = api.listarPartidos(session);
            DefaultComboBoxModel<Item> model = new DefaultComboBoxModel<>();
            for (JsonElement el : arr) {
                JsonObject p = el.getAsJsonObject();
                int idPartido = getInt(p, "id_partido", -1);
                String local = getStr(p, "equipo_local", "Local");
                String visita = getStr(p, "equipo_visitante", "Visitante");
                String fecha = getStr(p, "fecha_partido", "");
                String label = local + " vs " + visita + (fecha.isEmpty() ? "" : ("  |  " + fecha));
                model.addElement(new Item(idPartido, label));
            }
            cmbPartido.setModel(model);
            if (model.getSize() > 0) {
                cmbPartido.setSelectedIndex(0);
                cargarDisponibilidadPorPartido();
            }
        } catch (IOException ex) {
            setEstado("Error al cargar partidos: " + ex.getMessage());
        }
    }

    private void cargarDisponibilidadPorPartido() {
        Item item = (Item) cmbPartido.getSelectedItem();
        if (item == null) {
            setEstado("Selecciona un partido.");
            return;
        }
        idPartidoActual = item.id();

        try {
            JsonObject o = api.getPartido(idPartidoActual, session);
            String fechaStr = getStr(o, "fecha_partido", "");
            String estadioNombre = getStr(o, "estadio", "");
            idEstadioActual = o.has("id_estadio") && !o.get("id_estadio").isJsonNull()
                    ? o.get("id_estadio").getAsInt() : null;


            String fechaVisual = fechaStr;
            try {
                if (!fechaStr.isEmpty() && fechaStr.contains("T")) {
                    SimpleDateFormat formatoISO = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX");
                    formatoISO.setTimeZone(TimeZone.getTimeZone("UTC"));
                    Date fecha = formatoISO.parse(fechaStr);
                    SimpleDateFormat formatoSalida = new SimpleDateFormat("dd/MM/yyyy hh:mm a");
                    fechaVisual = formatoSalida.format(fecha);
                }
            } catch (Exception ignore) { /* si falla, deja la original */ }

            lblFecha.setText(fechaVisual);
            lblEstadio.setText(estadioNombre);

            JsonArray inv = api.inventarioPorPartido(idPartidoActual, session);


            Map<Integer, String> nombrePorId = new LinkedHashMap<>();
            Map<Integer, Double> precioPorId = new LinkedHashMap<>();
            try {
                JsonArray locs = api.listarLocalidades(session);
                for (var el : locs) {
                    JsonObject lo = el.getAsJsonObject();
                    int idLoc = getInt(lo, "id_localidad", -1);
                    String nombre = getStr(lo, "nombre", "");
                    double pr = getDouble(lo, "precio", 0.0);
                    if (idLoc != -1) {
                        nombrePorId.put(idLoc, nombre);
                        precioPorId.put(idLoc, pr);
                    }
                }
            } catch (Exception ignore) {}

            cacheLocalidades.clear();
            modeloLocalidades.setRowCount(0);

            for (JsonElement el : inv) {
                JsonObject it = el.getAsJsonObject();
                int idLoc = getInt(it, "id_localidad", -1);
                int total = getInt(it, "cantidad_total", 0);
                int disponible = getInt(it, "cantidad_disponible", 0);

                double precio = it.has("precio_unitario") && !it.get("precio_unitario").isJsonNull()
                        ? it.get("precio_unitario").getAsDouble()
                        : precioPorId.getOrDefault(idLoc, 0.0);

                String nombre = it.has("localidad") && !it.get("localidad").isJsonNull()
                        ? it.get("localidad").getAsString()
                        : nombrePorId.getOrDefault(idLoc, "Localidad");

                Integer idEst = idEstadioActual;
                if (it.has("id_estadio") && !it.get("id_estadio").isJsonNull()) {
                    idEst = it.get("id_estadio").getAsInt();
                }

                cacheLocalidades.put(idLoc, new LocalidadRow(idLoc, nombre, total, disponible, precio, idEst));
                modeloLocalidades.addRow(new Object[]{
                        nombre, total, disponible, DF.format(precio), idLoc, idEst
                });
            }

            if (modeloLocalidades.getRowCount() > 0) {
                tablaLocalidades.setRowSelectionInterval(0, 0);
            }

            setEstado("Disponibilidad actualizada.");
        } catch (IOException ex) {
            setEstado("Error al consultar disponibilidad: " + ex.getMessage());
        }
    }

    private static int getInt(JsonObject o, String k, int def) {
        try {
            return (o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsInt() : def;
        } catch (Exception e) { return def; }
    }
    private static double getDouble(JsonObject o, String k, double def) {
        try {
            return (o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsDouble() : def;
        } catch (Exception e) { return def; }
    }
    private static String getStr(JsonObject o, String k, String def) {
        try {
            return (o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : def;
        } catch (Exception e) { return def; }
    }


    public record Item(int id, String label) {
        @Override public String toString() { return label; }
    }


    private static class LocalidadRow {
        int id;
        String nombre;
        int total;
        int disponible;
        double precio;
        Integer idEstadio;

        LocalidadRow(int id, String nombre, int total, int disponible, double precio, Integer idEstadio) {
            this.id = id;
            this.nombre = nombre;
            this.total = total;
            this.disponible = disponible;
            this.precio = precio;
            this.idEstadio = idEstadio;
        }
    }

    private static JLabel labelDark(String txt) {
        JLabel l = new JLabel(txt);
        l.setForeground(Color.DARK_GRAY);
        return l;
    }

    private static void stylePrimary(JButton b) {
        b.setBackground(new Color(0x0EA5E9));
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(8,14,8,14));
        b.setOpaque(true);
    }

    private static void styleOutlined(JButton b) {
        b.setBackground(Color.WHITE);
        b.setForeground(Color.DARK_GRAY);
        b.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        b.setFocusPainted(false);
        b.setOpaque(true);
    }

    private static void styleSpinner(JSpinner sp) {
        sp.setPreferredSize(new Dimension(100, 28));
        JComponent editor = sp.getEditor();
        if (editor instanceof JSpinner.NumberEditor ne) {
            ne.getTextField().setBackground(Color.WHITE);
            ne.getTextField().setForeground(Color.DARK_GRAY);
            ne.getTextField().setCaretColor(Color.BLACK);
            ne.getTextField().setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        }
    }
}
