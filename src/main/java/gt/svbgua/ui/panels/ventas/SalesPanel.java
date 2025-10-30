package gt.svbgua.ui.panels.ventas;

import gt.svbgua.ui.panels.ventas.Carrito_Compras_Tabla;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TimeZone;
import java.util.Locale;

public class SalesPanel extends JPanel {
    private final ApiClient api;
    private final AuthSession session;

    private final JLabel lblFecha = new JLabel("", SwingConstants.CENTER);
    private final JLabel lblEstadio = new JLabel("", SwingConstants.CENTER);
    private final JLabel lblEstado = new JLabel("", SwingConstants.CENTER);
    private final JPanel headerPanel = new JPanel(new GridLayout(3, 1));

    private final Estadio_Doroteo_Render seatMap = new Estadio_Doroteo_Render();
    private final Carrito_Compras_Tabla carrito = new Carrito_Compras_Tabla();
    private final JComboBox<Item> cmbPartido = new JComboBox<>();

    // Por nombre normalizado
    private final Map<String, Double>  zonePrices = new LinkedHashMap<>();
    private final Map<String, Integer> disponibilidadZona = new LinkedHashMap<>();
    private final Map<String, Integer> mapNombreLocalidadToId = new LinkedHashMap<>();

    // Por ID de localidad (fuente de verdad)
    private final Map<Integer, Double>  precioPorLocalidad = new LinkedHashMap<>();
    private final Map<Integer, Integer> dispPorLocalidad   = new LinkedHashMap<>();

    private final Map<Integer, String> mapEstadios = new LinkedHashMap<>();
    private int idEstadioCargado = -1;

    private static String norm(String s) {
        if (s == null) return "";
        return s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    public SalesPanel(ApiClient api, AuthSession session) {
        this.api = api;
        this.session = session;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        seatMap.setPreferredSize(new Dimension(700, 700));

        JPanel rightPanel = new JPanel(new BorderLayout(10, 10));

        JPanel headerContainer = new JPanel(new BorderLayout(10, 10));
        headerContainer.setBackground(new Color(0x1E1E1E));
        headerContainer.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        cmbPartido.setFont(new Font("Segoe UI", Font.BOLD, 22));
        cmbPartido.setForeground(Color.WHITE);
        cmbPartido.setBackground(new Color(0x1E1E1E));
        cmbPartido.setBorder(BorderFactory.createEmptyBorder());
        cmbPartido.setFocusable(false);
        cmbPartido.setOpaque(false);
        cmbPartido.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                label.setHorizontalAlignment(SwingConstants.CENTER);
                label.setOpaque(true);
                label.setForeground(Color.WHITE);
                label.setBackground(isSelected ? new Color(0x333333) : new Color(0x1E1E1E));
                return label;
            }
        });
        cmbPartido.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton button = new JButton("▼");
                button.setFont(new Font("Segoe UI", Font.BOLD, 14));
                button.setForeground(Color.WHITE);
                button.setBackground(new Color(0x1E1E1E));
                button.setBorder(BorderFactory.createEmptyBorder());
                button.setFocusable(false);
                return button;
            }
            @Override
            public void paintCurrentValueBackground(Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                g.setColor(new Color(0x1E1E1E));
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });

        headerPanel.setOpaque(false);
        lblFecha.setForeground(Color.LIGHT_GRAY);
        lblEstadio.setForeground(Color.LIGHT_GRAY);
        lblEstado.setFont(new Font("Segoe UI", Font.BOLD, 14));
        headerPanel.add(lblFecha);
        headerPanel.add(lblEstadio);
        headerPanel.add(lblEstado);

        headerContainer.add(cmbPartido, BorderLayout.NORTH);
        headerContainer.add(headerPanel, BorderLayout.CENTER);

        carrito.setPreferredSize(new Dimension(400, 450));
        JPanel actions = new JPanel(new GridLayout(2,1,8,8));
        JButton btnVender = new JButton("Procesar Venta");
        JButton btnRefrescar = new JButton("Refrescar");
        btnVender.setBackground(new Color(0x00A86B)); btnVender.setForeground(Color.WHITE);
        btnRefrescar.setBackground(new Color(0x444444)); btnRefrescar.setForeground(Color.WHITE);
        actions.add(btnVender);
        actions.add(btnRefrescar);

        JPanel carritoContainer = new JPanel(new BorderLayout(10,10));
        carritoContainer.add(carrito, BorderLayout.CENTER);
        carritoContainer.add(actions, BorderLayout.SOUTH);

        rightPanel.add(headerContainer, BorderLayout.NORTH);
        rightPanel.add(carritoContainer, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, seatMap, rightPanel);
        split.setResizeWeight(0.7);
        split.setDividerSize(8);
        add(split, BorderLayout.CENTER);

        cmbPartido.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) { cargarPartidos(); }
            @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {}
            @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {}
        });

        cmbPartido.addActionListener(e -> actualizarEncabezadoPartido());

        seatMap.addZonaSelectionListener(zona -> {
            if (zona != null) mostrarDialogoZona(zona);
        });

        btnVender.addActionListener(e -> procesarVenta());
        btnRefrescar.addActionListener(e -> actualizarEncabezadoPartido());

        cargarEstadios();
        cargarPartidos();
    }

    private void cargarPartidos() {
        try {
            cmbPartido.removeAllItems();
            JsonArray ps = api.listarPartidos(session);
            for (var el : ps) {
                JsonObject o = el.getAsJsonObject();
                int id = o.get("id_partido").getAsInt();
                String label = getSafe(o,"equipo_local") + " vs " + getSafe(o,"equipo_visitante");
                cmbPartido.addItem(new Item(id, label));
            }
            if (cmbPartido.getItemCount() > 0) cmbPartido.setSelectedIndex(0);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Error cargando partidos: " + ex.getMessage());
        }
    }

    private void cargarEstadios() {
        try {
            mapEstadios.clear();
            JsonArray arr = api.getArray("/api/estadios/", session);
            for (var el : arr) {
                JsonObject o = el.getAsJsonObject();
                int id = o.get("id_estadio").getAsInt();
                String nombre = o.get("nombre").getAsString();
                mapEstadios.put(id, nombre);
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Error al cargar estadios: " + ex.getMessage());
        }
    }

    private void actualizarEncabezadoPartido() {
        Item partido = (Item) cmbPartido.getSelectedItem();
        if (partido == null) return;
        try {
            JsonObject o = api.getPartido(partido.id(), session);

            String fechaStr = getSafe(o, "fecha_partido");
            String fechaVisual = fechaStr;
            try {
                if (!fechaStr.isEmpty()) {
                    SimpleDateFormat formatoISO = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX");
                    formatoISO.setTimeZone(TimeZone.getTimeZone("UTC"));
                    Date fecha = formatoISO.parse(fechaStr);
                    SimpleDateFormat formatoSalida = new SimpleDateFormat("dd/MM/yyyy hh:mm a");
                    formatoSalida.setTimeZone(TimeZone.getDefault());
                    fechaVisual = formatoSalida.format(fecha);
                }
            } catch (Exception ignored) {}

            String estadio = "";
            int idEstadio = -1;
            if (o.has("id_estadio") && !o.get("id_estadio").isJsonNull()) {
                idEstadio = o.get("id_estadio").getAsInt();
                estadio = mapEstadios.getOrDefault(idEstadio, "Desconocido");
            }

            lblFecha.setText("Fecha: " + fechaVisual);
            lblEstadio.setText("Estadio: " + estadio);

            String estado = getSafe(o, "estado");
            lblEstado.setText("Estado: " + (estado == null ? "" : estado.toUpperCase()));
            if (estado != null) {
                switch (estado.toLowerCase()) {
                    case "programado" -> lblEstado.setForeground(new Color(0x00C853));
                    case "activo" -> lblEstado.setForeground(new Color(0xFFD600));
                    case "finalizado" -> lblEstado.setForeground(new Color(0xD50000));
                    default -> lblEstado.setForeground(Color.LIGHT_GRAY);
                }
            } else {
                lblEstado.setForeground(Color.LIGHT_GRAY);
            }

            if (idEstadio != -1) {
                if (idEstadio != idEstadioCargado) idEstadioCargado = idEstadio;
                cargarDisponibilidadPartido(partido.id(), idEstadio);
            }

        } catch (IOException e) {
            lblFecha.setText("");
            lblEstadio.setText("");
            lblEstado.setText("");
        }
    }

    private void cargarDisponibilidadPartido(int idPartido, int idEstadio) {
        try {
            zonePrices.clear();
            disponibilidadZona.clear();
            mapNombreLocalidadToId.clear();
            precioPorLocalidad.clear();
            dispPorLocalidad.clear();

            Map<Integer, String> nombrePorId = new LinkedHashMap<>();
            Map<Integer, Double> precioPorId = new LinkedHashMap<>();
            try {
                JsonArray locs = api.listarLocalidades(session);
                for (var el : locs) {
                    JsonObject o = el.getAsJsonObject();
                    int idLoc = o.get("id_localidad").getAsInt();
                    String nom = o.get("nombre").getAsString();
                    double pr = (o.has("precio") && !o.get("precio").isJsonNull()) ? o.get("precio").getAsDouble() : 0.0;
                    int estLoc = o.has("id_estadio") && !o.get("id_estadio").isJsonNull() ? o.get("id_estadio").getAsInt() : -1;
                    if (idEstadio <= 0 || estLoc == -1 || estLoc == idEstadio) {
                        nombrePorId.put(idLoc, nom);
                        precioPorId.put(idLoc, pr);
                    }
                }
            } catch (Exception ignore) {}

            // Inventario por partido
            JsonArray arr = api.inventarioPorPartido(idPartido, session);
            for (var el : arr) {
                JsonObject it = el.getAsJsonObject();

                int estadioItem = it.has("id_estadio") && !it.get("id_estadio").isJsonNull()
                        ? it.get("id_estadio").getAsInt() : -1;
                if (idEstadio > 0 && estadioItem != -1 && estadioItem != idEstadio) continue;

                int idLocalidad = it.has("id_localidad") && !it.get("id_localidad").isJsonNull()
                        ? it.get("id_localidad").getAsInt() : -1;
                if (idLocalidad <= 0) continue;

                String nombreRaw = (it.has("nombre") && !it.get("nombre").isJsonNull())
                        ? it.get("nombre").getAsString()
                        : nombrePorId.getOrDefault(idLocalidad, "LOC-" + idLocalidad);

                String key = norm(nombreRaw);

                double precio = (it.has("precio") && !it.get("precio").isJsonNull())
                        ? it.get("precio").getAsDouble()
                        : precioPorId.getOrDefault(idLocalidad, 0.0);

                int disp = it.has("cantidad_disponible") && !it.get("cantidad_disponible").isJsonNull()
                        ? it.get("cantidad_disponible").getAsInt() : 0;

                mapNombreLocalidadToId.put(key, idLocalidad);
                precioPorLocalidad.put(idLocalidad, precio);
                dispPorLocalidad.put(idLocalidad, disp);
                zonePrices.put(key, precio);
                disponibilidadZona.put(key, disp);
            }

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Error cargando disponibilidad: " + ex.getMessage());
        }
    }

    private void mostrarDialogoZona(String zona) {
        if (zona == null) return;

        String key = norm(zona);
        Integer idLocalidad = mapNombreLocalidadToId.get(key);
        if (idLocalidad == null) {
            JOptionPane.showMessageDialog(this,
                    "No se encontró la localidad para '" + zona + "'.",
                    "Localidad no encontrada", JOptionPane.WARNING_MESSAGE);
            return;
        }

        double precio = precioPorLocalidad.getOrDefault(idLocalidad, 0.0);
        if (precio <= 0) precio = zonePrices.getOrDefault(key, 0.0);
        if (precio <= 0) {
            try {
                JsonObject loc = api.getLocalidad(idLocalidad, session);
                if (loc.has("precio") && !loc.get("precio").isJsonNull())
                    precio = loc.get("precio").getAsDouble();
                precioPorLocalidad.put(idLocalidad, precio);
                zonePrices.put(key, precio);
            } catch (IOException ignore) {}
        }
        if (precio <= 0) {
            JOptionPane.showMessageDialog(this,
                    "No hay precio definido para '" + zona + "'. Verifica la localidad en el backend.",
                    "Precio inválido", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int disponibles = dispPorLocalidad.getOrDefault(idLocalidad, 0);
        if (disponibles <= 0) {
            JOptionPane.showMessageDialog(this, "No hay disponibilidad en " + zona, "Sin stock", JOptionPane.WARNING_MESSAGE);
            return;
        }

        final double precioF = precio; // efectivamente final para lambda
        JSpinner spCantidad = new JSpinner(new SpinnerNumberModel(1, 1, Math.min(disponibles, 50), 1));

        JLabel lblDisponibles = new JLabel("Disponibles: " + disponibles);
        JLabel lblSubtotal = new JLabel(String.format(Locale.US, "Subtotal: Q %.2f", precioF));

        JButton btnMas = new JButton("+");
        JButton btnMenos = new JButton("-");

        btnMas.addActionListener(e -> {
            int val = (int) spCantidad.getValue();
            SpinnerNumberModel model = (SpinnerNumberModel) spCantidad.getModel();
            int max = ((Number) model.getMaximum()).intValue();
            spCantidad.setValue(Math.min(val + 1, max));
        });

        btnMenos.addActionListener(e -> {
            int val = (int) spCantidad.getValue();
            spCantidad.setValue(Math.max(val - 1, 1));
        });

        spCantidad.addChangeListener(e -> {
            int qty = (int) spCantidad.getValue();
            lblSubtotal.setText(String.format(Locale.US, "Subtotal: Q %.2f", precioF * qty));
        });

        JPanel cantidadPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        cantidadPanel.add(btnMenos);
        cantidadPanel.add(spCantidad);
        cantidadPanel.add(btnMas);

        JPanel panel = new JPanel(new GridLayout(4, 1, 5, 5));
        panel.add(new JLabel("Zona: " + zona));
        panel.add(lblDisponibles);
        panel.add(cantidadPanel);
        panel.add(lblSubtotal);

        int result = JOptionPane.showConfirmDialog(
                this, panel, "Agregar al carrito",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE
        );

        if (result == JOptionPane.OK_OPTION) {
            int qty = (int) spCantidad.getValue();
            carrito.agregarProducto(zona, qty, precioF);

            Color original = carrito.getBackground();
            carrito.setBackground(new Color(0x2E7D32));
            Timer t = new Timer(200, ev -> carrito.setBackground(original));
            t.setRepeats(false);
            t.start();
        }
    }

    private String getSafe(JsonObject o, String k) {
        return (o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : "";
    }

private void procesarVenta() {
    try {
        Item partido = (Item) cmbPartido.getSelectedItem();
        if (partido == null) {
            JOptionPane.showMessageDialog(this, "Selecciona un partido.", "Validación", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int idPartido = partido.id();

        var items = carrito.getItems();
        if (items == null || items.isEmpty()) {
            JOptionPane.showMessageDialog(this, "El carrito está vacío.", "Validación", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Agrupar por localidad con su precio unitario
        class Sum { int cant; double unit; }
        Map<Integer, Sum> porLocalidad = new LinkedHashMap<>();

        for (var f : items) {
            String key = norm(f.zona);
            Integer idLocalidad = mapNombreLocalidadToId.get(key);
            if (idLocalidad == null) {
                JOptionPane.showMessageDialog(this, "No se encontró id_localidad para '" + f.zona + "'.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            double unit = precioPorLocalidad.getOrDefault(idLocalidad, 0.0);
            if (unit <= 0 && f.precioUnitario > 0) unit = f.precioUnitario;
            if (unit <= 0) unit = zonePrices.getOrDefault(key, 0.0);
            if (unit <= 0) {
                try {
                    JsonObject loc = api.getLocalidad(idLocalidad, session);
                    if (loc.has("precio") && !loc.get("precio").isJsonNull())
                        unit = loc.get("precio").getAsDouble();
                    precioPorLocalidad.put(idLocalidad, unit);
                } catch (IOException ignore) {}
            }
            if (unit <= 0) {
                JOptionPane.showMessageDialog(this,
                        "Precio no definido para '" + f.zona + "'. Verifica la localidad en el backend.",
                        "Precio inválido", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Sum s = porLocalidad.get(idLocalidad);
            if (s == null) { s = new Sum(); s.unit = unit; porLocalidad.put(idLocalidad, s); }
            s.cant += f.cantidad;
        }

        // Validar stock
        for (var e : porLocalidad.entrySet()) {
            int idLoc = e.getKey();
            int pedir = e.getValue().cant;
            int disp = dispPorLocalidad.getOrDefault(idLoc, 0);
            if (pedir > disp) {
                JOptionPane.showMessageDialog(this,
                        "No hay suficientes boletos para la localidad " + idLoc + ". Disponibles: " + disp,
                        "Stock insuficiente", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        // Descontar primero en inventario (seguro)
        for (var e : porLocalidad.entrySet()) {
            int idLocalidad = e.getKey();
            int cant = e.getValue().cant;
            api.descontarInventario(session, idPartido, idLocalidad, cant);
        }


        double totalVenta = 0.0;
        int totalBoletos = 0;
        for (var e : porLocalidad.entrySet()) {
            Sum s = e.getValue();
            totalVenta  += s.cant * s.unit;
            totalBoletos += s.cant;
        }

        int idVenta = api.crearVenta(session, session.getIdUsuario(), totalVenta, totalBoletos);
        // Crear detalles
        String baseFactura = "F-" + session.getIdUsuario() + "-" + System.currentTimeMillis();
        int idx = 1;
        for (var e : porLocalidad.entrySet()) {
            int idLocalidad = e.getKey();
            Sum s = e.getValue();
            String numeroFactura = baseFactura + "-" + (idx++);
            api.crearDetalleVenta(session, idVenta, idPartido, idLocalidad, s.cant, s.unit, numeroFactura);
        }

        JOptionPane.showMessageDialog(this,
                "Venta procesada.\nID Venta: " + idVenta + "\nTotal: Q" + String.format(Locale.US, "%.2f", totalVenta)
                        + "\nBoletos: " + totalBoletos,
                "Éxito", JOptionPane.INFORMATION_MESSAGE);

        carrito.limpiar();
        actualizarEncabezadoPartido();

    } catch (IOException ex) {
        JOptionPane.showMessageDialog(this, "Error al procesar venta: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
    } catch (Exception ex) {
        JOptionPane.showMessageDialog(this, "Error inesperado: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
    }
}


    public record Item(int id, String label) {
        @Override public String toString() { return label; }
    }
}
