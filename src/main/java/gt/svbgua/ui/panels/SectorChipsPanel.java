package gt.svbgua.ui.panels;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Selector simple de sectores (N, NE, E, SE, S, SW, W, NW) con límite de selección. */
public class SectorChipsPanel extends JPanel {
    private static final String[] SECTORES = {"N","NE","E","SE","S","SW","W","NW"};
    private final JToggleButton[] btns = new JToggleButton[SECTORES.length];
    private int selectionLimit = 1;

    public SectorChipsPanel() {
        setLayout(new GridLayout(2, 4, 10, 10));
        setBorder(BorderFactory.createTitledBorder("Sectores"));
        for (int i = 0; i < SECTORES.length; i++) {
            final int idx = i;
            btns[i] = new JToggleButton(SECTORES[i]);
            btns[i].setFont(new Font("Segoe UI", Font.BOLD, 14));
            btns[i].setMargin(new Insets(8,10,8,10));
            btns[i].addActionListener(e -> {
                if (btns[idx].isSelected() && getSelectedCount() > selectionLimit) {
                    // No permitir exceder el límite
                    btns[idx].setSelected(false);
                }
            });
            add(btns[i]);
        }
    }

    public void setSelectionLimit(int limit) {
        this.selectionLimit = Math.max(1, limit);
        while (getSelectedCount() > selectionLimit) {
            for (int i = btns.length - 1; i >= 0 && getSelectedCount() > selectionLimit; i--) {
                if (btns[i].isSelected()) btns[i].setSelected(false);
            }
        }
    }

    public void clearSelection() {
        for (var b : btns) b.setSelected(false);
    }

    public void setAllEnabled(boolean enabled) {
        for (var b : btns) b.setEnabled(enabled);
    }


    public List<String> getSelectedLabels() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < btns.length; i++) if (btns[i].isSelected()) out.add(SECTORES[i]);
        return out;
    }


    public Set<Integer> getSelectedIndices() {
        Set<Integer> out = new LinkedHashSet<>();
        for (int i = 0; i < btns.length; i++) if (btns[i].isSelected()) out.add(i);
        return out;
    }

    private int getSelectedCount() {
        int c = 0;
        for (var b : btns) if (b.isSelected()) c++;
        return c;
    }
}
