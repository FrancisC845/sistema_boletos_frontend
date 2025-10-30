package gt.svbgua.ui;

import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.JTextComponent;
import java.awt.*;
import static java.awt.Frame.MAXIMIZED_BOTH;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import static javax.swing.WindowConstants.EXIT_ON_CLOSE;

public class LoginDialog extends JFrame {

    private final ApiClient api;
    private final AuthSession session;

    // UI
    private JTextField txtUsuario;
    private JPasswordField txtPassword;
    private JLabel lblError;
    private JLabel lblStatus;
    private JLabel lblCaps;
    private JButton btnLogin;

    // Recursos
    private Image stadiumImage;     
    private ImageIcon logoIcon;       
    private char defaultEcho;

    public LoginDialog(ApiClient api, AuthSession session) {
        super("SVB-GUA | Iniciar sesión");
        this.api = api;
        this.session = session;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setExtendedState(MAXIMIZED_BOTH);     
        setMinimumSize(new Dimension(1200, 750));

        loadResources();
        setContentPane(buildRoot());
        wireShortcuts();
    }

    /* ===================== UI ===================== */

    private JComponent buildRoot() {
        JPanel root = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(new Color(0xEEF2F7));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };

        
        JPanel hero = new JPanel(null) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth(), h = getHeight();

                
                if (stadiumImage != null) {
                    int imgW = stadiumImage.getWidth(null);
                    int imgH = stadiumImage.getHeight(null);
                    double scale = Math.max((double) w / imgW, (double) h / imgH);
                    int dw = (int) (imgW * scale);
                    int dh = (int) (imgH * scale);
                    int dx = (w - dw) / 2;
                    int dy = (h - dh) / 2;
                    g2.drawImage(stadiumImage, dx, dy, dw, dh, null);
                } else {
                    g2.setPaint(new GradientPaint(0, 0, new Color(0x60A5FA), w, h, new Color(0x1D4ED8)));
                    g2.fillRect(0, 0, w, h);
                }

              
                g2.setPaint(new GradientPaint(0, 0, new Color(0, 34, 102, 150),
                        w, h, new Color(0, 82, 204, 150)));
                g2.fillRect(0, 0, w, h);

                
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.06f));
                g2.setColor(Color.white);
                for (int y = 0; y < h; y += 24) {
                    for (int x = 0; x < w; x += 24) {
                        g2.fillOval(x, y, 2, 2);
                    }
                }
                g2.dispose();
            }
        };
        hero.setPreferredSize(new Dimension(460, 600));
        hero.setOpaque(true);

  
        int logoY = 220;    
        int titleY = logoY + 220; 

        JLabel heroLogo = new JLabel(logoIcon != null ? logoIcon : UIManager.getIcon("OptionPane.informationIcon"));
      
        heroLogo.setBounds(250, logoY, 200, 200);
        hero.add(heroLogo);

        JLabel heroTitle = new JLabel(
            "<html><div style='color:#FFFFFF;font-weight:700;font-size:26px;"
          + "text-shadow:1px 1px 4px rgba(0,0,0,0.6);'>"
          + "Selección Nacional de Guatemala</div>"
          + "<div style='color:#E6F0FF;font-size:12px;margin-top:1px;"
          + "text-shadow:1px 1px 4px rgba(0,0,0,0.6);'>"
          + "Sistema de venta en taquilla (SVB-GUA)</div></html>");
        heroTitle.setBounds(100, titleY, 720, 72);
        hero.add(heroTitle);

       
        JPanel rightWrap = new JPanel(new GridBagLayout());
        rightWrap.setOpaque(false);

        JPanel card = new ShadowRoundedPanel(22, 18);
        card.setOpaque(false);
        card.setLayout(new GridBagLayout());
        card.setPreferredSize(new Dimension(480, 460));
        card.setBorder(new EmptyBorder(28, 32, 28, 32));

        int r = 0;

        JLabel title = new JLabel("SVB-GUA • Acceso");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(new Color(0x0F172A));
        card.add(title, gbc(0, r++, 2, 1, 1, 0, GridBagConstraints.WEST, new Insets(0,0,18,0)));

        JLabel lUser = fieldLabel("Usuario");
        txtUsuario = tallField();
        card.add(lUser,      gbc(0, r,   2, 1, 1, 0, GridBagConstraints.WEST));
        card.add(txtUsuario, gbc(0, ++r, 2, 1, 1, 0));

        JLabel lPass = fieldLabel("Contraseña");
        txtPassword = new JPasswordField(20);
        defaultEcho = txtPassword.getEchoChar();
        styleTallField(txtPassword);
        card.add(lPass,       gbc(0, ++r, 2, 1, 1, 0, GridBagConstraints.WEST));
        card.add(txtPassword, gbc(0, ++r, 2, 1, 1, 0));

        lblCaps = new JLabel(" ");
        lblCaps.setForeground(new Color(0x6B7280));
        lblCaps.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        card.add(lblCaps, gbc(0, ++r, 2, 1, 1, 0, GridBagConstraints.WEST, new Insets(2,2,2,2)));
        txtPassword.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { updateCaps(); }
            @Override public void keyReleased(KeyEvent e) { updateCaps(); }
        });

        JCheckBox chkShow = new JCheckBox("Mostrar contraseña");
        chkShow.setOpaque(false);
        chkShow.addActionListener(e -> txtPassword.setEchoChar(chkShow.isSelected() ? (char)0 : defaultEcho));
        card.add(chkShow, gbc(0, ++r, 2, 1, 1, 0, GridBagConstraints.WEST, new Insets(4,2,12,2)));

        btnLogin = new GradientButton("Iniciar Sesión");
        btnLogin.addActionListener(e -> attemptLogin());
        card.add(btnLogin, gbc(0, ++r, 2, 1, 0, 0, GridBagConstraints.CENTER, new Insets(2,0,2,0)));

        lblStatus = new JLabel(" ");
        lblStatus.setForeground(new Color(0x6B7280));
        lblError = new JLabel(" ");
        lblError.setForeground(new Color(0xDC2626));
        lblError.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        card.add(lblStatus, gbc(0, ++r, 2, 1, 1, 0, GridBagConstraints.EAST, new Insets(6,0,2,0)));
        card.add(lblError,  gbc(0, ++r, 2, 1, 1, 0, GridBagConstraints.WEST, new Insets(2,0,0,0)));

        JLabel footer = new JLabel("© " + java.time.Year.now().getValue() + " SVB-GUA • Selección Nacional de Guatemala");
        footer.setForeground(new Color(0x6B7280));
        footer.setBorder(new EmptyBorder(10,16,10,16));

        root.add(hero, gbc(0,0,1,1,1,1));
        rightWrap.add(card, gbc(0,0,1,1,1,1));
        root.add(rightWrap, gbc(1,0,1,1,1,1));
        root.add(footer, gbc(0,1,2,1,0,0, GridBagConstraints.CENTER, new Insets(0,0,12,0)));

        return root;
    }

    /* ===================== Atajos ===================== */

    private void wireShortcuts() {
        KeyAdapter enter = new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) attemptLogin();
            }
        };
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) {
                txtUsuario.requestFocusInWindow();
            }
        });
        txtUsuario.addKeyListener(enter);
        txtPassword.addKeyListener(enter);
    }

    /* ===================== Lógica ===================== */

    private void attemptLogin() {
        lblError.setText(" ");
        lblStatus.setText("Validando…");

        String user = txtUsuario.getText().trim();
        String pass = new String(txtPassword.getPassword());

        if (user.isEmpty() || pass.isEmpty()) {
            showError("Ingresa tu usuario y contraseña.");
            return;
        }

        setControlsEnabled(false);
        JDialog progress = spinnerDialog(this, "Validando…");

        SwingWorker<Void,Void> worker = new SwingWorker<>() {
            String error;
            @Override protected Void doInBackground() {
                try {
                    api.login(user, pass, session);
                    boolean ok = false;
                    try {
                        String tok = session.getToken();
                        ok = (tok != null && !tok.isBlank());
                    } catch (Throwable ignored) {}
                    if (!ok) { try { ok = (session.getIdUsuario() > 0); } catch (Throwable ignored) {} }
                    if (!ok) error = "Credenciales incorrectas.";
                } catch (Exception ex) {
                    error = ex.getMessage();
                }
                return null;
            }
            @Override protected void done() {
                progress.dispose();
                if (error != null) {
                    showError(error);
                } else {
                    lblStatus.setText("¡Bienvenido!");
                    SwingUtilities.invokeLater(() -> {
                        MainFrame mf = new MainFrame(api, session);
                        mf.setVisible(true);
                        dispose();
                    });
                }
            }
        };
        worker.execute();
    }

    /* ===================== Recursos ===================== */

    private void loadResources() {
        try (InputStream in = getClass().getResourceAsStream("/images/stadium_bg.jpg")) {
            if (in != null) stadiumImage = ImageIO.read(in);
        } catch (Exception ignored) {}
        try (InputStream in = getClass().getResourceAsStream("/images/logo.png")) {
            if (in != null) {
                BufferedImage img = ImageIO.read(in);
                int maxW = 180, maxH = 180;
                int w = img.getWidth(), h = img.getHeight();
                double s = Math.min(1.0, Math.min((double)maxW/w, (double)maxH/h));
                Image scaled = (s < 1.0) ? img.getScaledInstance((int)(w*s), (int)(h*s), Image.SCALE_SMOOTH) : img;
                logoIcon = new ImageIcon(scaled);
            }
        } catch (Exception ignored) {}
    }

    /* ===================== Utilidades ===================== */

    private void showError(String msg) {
        lblStatus.setText(" ");
        lblError.setText("⚠ " + (msg == null ? "Error desconocido" : msg));
        setControlsEnabled(true);
        txtPassword.requestFocusInWindow();
        txtPassword.selectAll();
    }

    private void setControlsEnabled(boolean enabled) {
        txtUsuario.setEnabled(enabled);
        txtPassword.setEnabled(enabled);
        btnLogin.setEnabled(enabled);
    }

    private void updateCaps() {
        try {
            boolean caps = Toolkit.getDefaultToolkit().getLockingKeyState(KeyEvent.VK_CAPS_LOCK);
            lblCaps.setText(caps ? "Bloq Mayús activado" : " ");
        } catch (Exception ignore) {
            lblCaps.setText(" ");
        }
    }

    private JTextField tallField() {
        JTextField tf = new JTextField(20);
        styleTallField(tf);
        return tf;
    }
    private void styleTallField(JTextComponent tf) {
        tf.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xCBD5E1)),
                new EmptyBorder(10, 12, 10, 12)
        ));
    }
    private JLabel fieldLabel(String t) {
        JLabel l = new JLabel(t);
        l.setForeground(new Color(0x334155));
        l.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        return l;
    }

    private GridBagConstraints gbc(int x, int y, int w, int h, double wx, double wy) {
        return gbc(x, y, w, h, wx, wy, GridBagConstraints.CENTER, new Insets(0, 0, 0, 0));
    }
    private GridBagConstraints gbc(int x, int y, int w, int h, double wx, double wy, int anchor) {
        return gbc(x, y, w, h, wx, wy, anchor, new Insets(0, 0, 0, 0));
    }
    private GridBagConstraints gbc(int x, int y, int w, int h, double wx, double wy, int anchor, Insets in) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx=x; c.gridy=y; c.gridwidth=w; c.gridheight=h;
        c.weightx=wx; c.weighty=wy; c.insets=in;
        c.fill = (w == 2) ? GridBagConstraints.HORIZONTAL : GridBagConstraints.BOTH;
        c.anchor=anchor;
        return c;
    }


    private GridBagConstraints gbc(int x, int y, int w, int h, int wx, int wy) {
        return gbc(x, y, w, h, (double) wx, (double) wy, GridBagConstraints.CENTER, new Insets(0, 0, 0, 0));
    }
    private GridBagConstraints gbc(int x, int y, int w, int h, int wx, int wy, int anchor) {
        return gbc(x, y, w, h, (double) wx, (double) wy, anchor, new Insets(0, 0, 0, 0));
    }
    private GridBagConstraints gbc(int x, int y, int w, int h, int wx, int wy, int anchor, Insets in) {
        return gbc(x, y, w, h, (double) wx, (double) wy, anchor, in);
    }

    private JDialog spinnerDialog(Window owner, String text) {
        JDialog d = new JDialog(owner, " ", Dialog.ModalityType.MODELESS);
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 12));
        p.add(new JLabel(text));
        p.add(new JProgressBar(){{
            setIndeterminate(true);
            setPreferredSize(new Dimension(140, 16));
        }});
        d.setContentPane(p);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setAlwaysOnTop(true);
        return d;
    }

    static class ShadowRoundedPanel extends JPanel {
        private final int arc;
        private final int shadow;
        public ShadowRoundedPanel(int arc, int shadow) { this.arc = arc; this.shadow = shadow; }
        @Override protected void paintComponent(Graphics g) {
            int w = getWidth(), h = getHeight();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = shadow; i >= 1; i--) {
                float alpha = 0.06f * (i / (float)shadow);
                g2.setColor(new Color(0, 0, 0, (int)(alpha * 255)));
                g2.fillRoundRect(i, i, w - 2*i, h - 2*i, arc, arc);
            }
            g2.setColor(new Color(255,255,255, 245));
            g2.fillRoundRect(shadow, shadow, w - 2*shadow, h - 2*shadow, arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static class GradientButton extends JButton {
        private boolean hover;
        public GradientButton(String text) {
            super(text);
            setFocusPainted(false);
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 15));
            setBorder(new EmptyBorder(12, 18, 12, 18));
            setContentAreaFilled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
            });
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Color c1 = hover ? new Color(0x1C3AA9) : new Color(0x2563EB);
            Color c2 = new Color(0x1D4ED8);
            g2.setPaint(new GradientPaint(0, 0, c1, 0, h, c2));
            g2.fillRoundRect(0, 0, w, h, 14, 14);
            super.paintComponent(g);
            g2.dispose();
        }
        @Override public void updateUI() { super.updateUI(); setContentAreaFilled(false); }
    }
}
