package env.view;

import env.model.Arena2DModel;
import env.model.FireStationModelImpl;
import env.model.Vector2D;
import javax.swing.*;
import java.awt.*;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class Arena2DGuiView extends JFrame implements Arena2DView {

    private static final Random RAND = new Random();

    /** Generates a moderately bright random agent color. */
    private static Color randomColor() {
        return new Color(RAND.nextInt(200), RAND.nextInt(200), RAND.nextInt(200));
    }

    /** Creates a readable foreground color by inverting the supplied color. */
    private static Color negateColor(Color color) {
        return new Color(255 - color.getRed(), 255 - color.getGreen(), 255 - color.getBlue(), color.getAlpha());
    }

    private FireStationModelImpl model;
    private final Map<Vector2D, JButton> buttonsGrid = new HashMap<>();
    private final Map<String, Color> agentColors = new HashMap<>();

    /** Builds the simulation grid and action-speed controls. */
    public Arena2DGuiView(FireStationModelImpl model) {
        this.model = model;

        JPanel contentPane = new JPanel(new BorderLayout());
        JPanel grid = new JPanel(new GridLayout(model.getHeight(), model.getWidth()));
        for (int y = 0; y < model.getHeight(); y++) {
            for (int x = 0; x < model.getWidth(); x++) {
                JButton b = new JButton(" ");
                b.setMargin(new Insets(2, 2, 2, 2));
                b.setFont(b.getFont().deriveFont(10f));
                grid.add(b);
                buttonsGrid.put(Vector2D.of(x, y), b);
            }
        }
        contentPane.add(grid, BorderLayout.CENTER);
        JPanel speedPanel = new JPanel(new BorderLayout(8, 0));
        speedPanel.add(new JLabel("Slower"), BorderLayout.WEST);
        JSlider slider = new JSlider(JSlider.HORIZONTAL, 1, 60, 50);
        slider.setMajorTickSpacing(10);
        slider.setPaintTicks(true);
        speedPanel.add(slider, BorderLayout.CENTER);
        speedPanel.add(new JLabel("Faster"), BorderLayout.EAST);
        contentPane.add(speedPanel, BorderLayout.SOUTH);
        model.setActionDelayMillis(3000 - (int) Math.round((slider.getValue() - 1) * (2984.0 / 59)));
        slider.addChangeListener(e -> {
            int delayMillis = 3000 - (int) Math.round((slider.getValue() - 1) * (2984.0 / 59));
            model.setActionDelayMillis(delayMillis);
        });
        setContentPane(contentPane);
        setTitle("Fire Station MAS Simulation");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    /** Returns the stable color assigned to an agent. */
    private Color getColorForAgent(String agent) {
        if (!agentColors.containsKey(agent)) {
            agentColors.put(agent, randomColor());
        }
        return agentColors.get(agent);
    }

    /** Formats the role and number shown for an agent. */
    private String getAgentCaption(String agent) {
        if (agent.startsWith("firefighter")) {
            return "firefighter " + agentNumber(agent, "firefighter");
        }
        if (agent.startsWith("civilian")) {
            return "civilian " + agentNumber(agent, "civilian");
        }
        return agent;
    }

    /** Extracts an agent number, defaulting to one when no numeric suffix exists. */
    private String agentNumber(String agent, String type) {
        String suffix = agent.substring(type.length());
        return suffix.matches("\\d+") ? suffix : "1";
    }

    /** Returns the model rendered by this view. */
    @Override
    public Arena2DModel getModel() {
        return model;
    }

    /** Redraws station cells, fires, and agents from the current model state. */
    private void updateView() {
        buttonsGrid.forEach((pos, b) -> {
            b.setText(" ");
            if (model.isStationPosition(pos)) {
                b.setText("FIRESTATION");
                b.setBackground(Color.LIGHT_GRAY);
                b.setForeground(Color.BLACK);
            } else {
                b.setBackground(Color.WHITE);
                b.setForeground(UIManager.getColor("Button.foreground"));
            }
            b.setEnabled(true);
        });

        model.getFires().forEach(firePos -> {
            JButton b = buttonsGrid.get(firePos);
            if (b != null) {
                b.setText("FIRE " + model.getFireNumber(firePos));
                b.setBackground(Color.RED);
                b.setForeground(Color.WHITE);
            }
        });

        Map<Vector2D, List<String>> agentsByPosition = new HashMap<>();
        model.getAllAgents().forEach(a -> {
            Vector2D pos = model.getAgentPosition(a);
            agentsByPosition.computeIfAbsent(pos, ignored -> new ArrayList<>()).add(a);
        });

        agentsByPosition.forEach((pos, agents) -> {
            JButton b = buttonsGrid.get(pos);
            if (b == null) {
                return;
            }
            agents.sort(String::compareTo);
            StringBuilder caption = new StringBuilder("<html><center>");
            if (model.isStationPosition(pos)) {
                caption.append("FIRESTATION<br>");
            }
            for (String agent : agents) {
                caption.append(getAgentCaption(agent))
                        .append(" ")
                        .append(model.getAgentDirection(agent).getSymbol());
                if (agent.startsWith("firefighter")) {
                    caption.append("<br>WATER ")
                            .append(model.getWaterLevel(agent))
                            .append("/")
                            .append(FireStationModelImpl.WATER_CAPACITY);
                }
                caption.append("<br>");
            }
            caption.append("</center></html>");
            b.setText(caption.toString());

            Color color = getColorForAgent(agents.get(0));
            b.setBackground(color);
            b.setForeground(negateColor(color));
            b.setEnabled(false);
        });
        repaint();
    }

    /** Schedules a redraw on Swing's event-dispatch thread. */
    @Override
    public void notifyModelChanged() {
        try {
            SwingUtilities.invokeAndWait(this::updateView);
        } catch (InterruptedException | InvocationTargetException e) {
            e.printStackTrace();
        }
    }
}