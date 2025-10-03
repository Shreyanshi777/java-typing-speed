import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.Timer;
import java.util.TimerTask;
import java.util.List;
import java.util.stream.Collectors;

public class TypingSpeedTester extends JFrame {
    // UI Components
    private JLabel sentenceLabel, resultLabel;
    private JLabel remainingLabel, wpmLabel, accuracyLabel, correctWordsLabel;
    private JTextPane inputPane;
    private JButton startButton;
    private JSpinner timeSpinner;

    // Metrics (keep all advanced metrics for internal use)
    private int totalTestSeconds = 60, elapsedSeconds = 0, remainingSeconds = 60;
    private int totalWordsAttempted = 0, correctWords = 0, incorrectWords = 0;
    private int totalKeystrokes = 0, correctKeystrokes = 0, wrongKeystrokes = 0, backspacesUsed = 0;
    private int bestStreak = 0, currentStreak = 0, grossWpm = 0, netWpm = 0, cpm = 0;
    private double wordAccuracy = 0, overallAccuracy = 0, errorRate = 0;
    private Set<String> mistypedWords = new HashSet<>();
    private boolean running = false;
    private Timer timer;
    private String[] sentences = {
            "The quick brown fox jumps over the lazy dog.",
            "Java is a popular programming language.",
            "Practice makes perfect in coding.",
            "Always comment your code for clarity.",
            "Debugging is twice as hard as writing the code."
    };
    private int sentenceIndex = 0;
    private String currentSentence = sentences[0];
    private List<String> leaderboard = new ArrayList<>();

    public TypingSpeedTester() {
        setTitle("Typing Speed Tester");
        setSize(700, 350);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.decode("#f4f4f9"));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        add(panel);

        // Essential stats panel
        JPanel statsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 5));
        statsPanel.setBackground(Color.decode("#f4f4f9"));

        remainingLabel = statLabel("Time: 0s");
        wpmLabel = statLabel("WPM: 0");
        accuracyLabel = statLabel("Accuracy: 0%");
        correctWordsLabel = statLabel("Score: 0");

        statsPanel.add(remainingLabel);
        statsPanel.add(wpmLabel);
        statsPanel.add(accuracyLabel);
        statsPanel.add(correctWordsLabel);

        panel.add(statsPanel, BorderLayout.NORTH);

        // Sentence display
        sentenceLabel = new JLabel("Set time and press Start!", SwingConstants.CENTER);
        sentenceLabel.setFont(new Font("Verdana", Font.BOLD, 22));
        sentenceLabel.setForeground(Color.decode("#333333"));
        sentenceLabel.setBorder(BorderFactory.createEmptyBorder(20, 0, 20, 0));
        panel.add(sentenceLabel, BorderLayout.CENTER);

        // Input pane
        inputPane = new JTextPane();
        inputPane.setFont(new Font("Consolas", Font.PLAIN, 20));
        inputPane.setEnabled(false);
        inputPane.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.decode("#cccccc"), 2, true),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        JScrollPane scrollPane = new JScrollPane(inputPane);
        scrollPane.setPreferredSize(new Dimension(0, 60));
        panel.add(scrollPane, BorderLayout.SOUTH);

        // Right side controls
        JPanel rightPanel = new JPanel();
        rightPanel.setLayout(new BoxLayout(rightPanel, BoxLayout.Y_AXIS));
        rightPanel.setBackground(Color.decode("#f4f4f9"));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 0));

        JPanel timePanel = new JPanel();
        timePanel.setBackground(Color.decode("#f4f4f9"));
        timePanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel timeLabel = new JLabel("Duration (min): ");
        timeLabel.setFont(new Font("Verdana", Font.PLAIN, 16));
        timeSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 20, 1));
        timeSpinner.setFont(new Font("Verdana", Font.BOLD, 18));
        timePanel.add(timeLabel);
        timePanel.add(timeSpinner);

        startButton = new JButton("START");
        startButton.setFont(new Font("Verdana", Font.BOLD, 22));
        startButton.setBackground(new Color(76, 175, 80));
        startButton.setForeground(Color.WHITE);
        startButton.setFocusPainted(false);
        startButton.setBorder(BorderFactory.createEmptyBorder(15, 40, 15, 40));
        startButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        startButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        startButton.setUI(new RoundedButtonUI());

        rightPanel.add(Box.createVerticalGlue());
        rightPanel.add(timePanel);
        rightPanel.add(Box.createRigidArea(new Dimension(0, 30)));
        rightPanel.add(startButton);
        rightPanel.add(Box.createVerticalGlue());

        panel.add(rightPanel, BorderLayout.EAST);

        // Result label
        resultLabel = new JLabel("", SwingConstants.CENTER);
        resultLabel.setFont(new Font("Verdana", Font.BOLD, 18));
        resultLabel.setForeground(new Color(41, 128, 185));
        panel.add(resultLabel, BorderLayout.AFTER_LAST_LINE);

        // Actions
        startButton.addActionListener(e -> startGame());
        inputPane.addKeyListener(new KeyAdapter() {
            public void keyTyped(KeyEvent e) {
                if (!running)
                    return;
                totalKeystrokes++;
                if (e.getKeyChar() == '\b')
                    backspacesUsed++;
            }

            public void keyReleased(KeyEvent e) {
                if (!running)
                    return;
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    checkSentence();
                } else if (e.getKeyChar() == ' ' || e.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
                    highlightWords();
                }
            }
        });
    }

    private JLabel statLabel(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("Verdana", Font.BOLD, 18));
        label.setForeground(new Color(44, 62, 80));
        label.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        label.setPreferredSize(new Dimension(170, 40));
        return label;
    }

    private void startGame() {
        running = true;
        resetMetrics();
        int minutes = (Integer) timeSpinner.getValue();
        totalTestSeconds = minutes * 60;
        elapsedSeconds = 0;
        remainingSeconds = totalTestSeconds;
        inputPane.setEnabled(true);
        inputPane.setText("");
        inputPane.requestFocus();
        showNextSentence();
        updateStats();
        if (timer != null)
            timer.cancel();
        timer = new Timer();
        timer.scheduleAtFixedRate(new TimerTask() {
            public void run() {
                SwingUtilities.invokeLater(() -> {
                    elapsedSeconds++;
                    remainingSeconds = totalTestSeconds - elapsedSeconds;
                    updateStats();
                    if (remainingSeconds <= 0)
                        endGame();
                });
            }
        }, 1000, 1000);
    }

    private void resetMetrics() {
        totalWordsAttempted = correctWords = incorrectWords = totalKeystrokes = correctKeystrokes = wrongKeystrokes = backspacesUsed = 0;
        bestStreak = currentStreak = grossWpm = netWpm = cpm = 0;
        wordAccuracy = overallAccuracy = errorRate = 0;
        mistypedWords.clear();
        resultLabel.setText("");
    }

    private void showNextSentence() {
        currentSentence = sentences[sentenceIndex];
        sentenceLabel.setText(currentSentence);
        inputPane.setText("");
        highlightWords();
        sentenceIndex = (sentenceIndex + 1) % sentences.length;
    }

    private void highlightWords() {
        String typed = inputPane.getText().replace("\n", "");
        String[] typedWords = typed.split(" ");
        String[] targetWords = currentSentence.split(" ");
        StyledDocument doc = inputPane.getStyledDocument();
        StyleContext sc = StyleContext.getDefaultStyleContext();
        Style defaultStyle = sc.getStyle(StyleContext.DEFAULT_STYLE);
        Style redStyle = doc.addStyle("RED", null);
        StyleConstants.setForeground(redStyle, Color.RED);
        doc.setCharacterAttributes(0, typed.length(), defaultStyle, true);
        int pos = 0;
        for (int i = 0; i < typedWords.length - 1; i++) {
            String word = typedWords[i];
            if (i < targetWords.length && !word.equalsIgnoreCase(targetWords[i])) {
                doc.setCharacterAttributes(pos, word.length(), redStyle, true);
            }
            pos += word.length() + 1;
        }
    }

    private void checkSentence() {
        if (!running)
            return;
        String typed = inputPane.getText().replace("\n", "").trim();
        String[] typedWords = typed.split(" ");
        String[] targetWords = currentSentence.split(" ");
        totalWordsAttempted += typedWords.length;
        for (int i = 0; i < Math.min(typedWords.length, targetWords.length); i++) {
            if (typedWords[i].equalsIgnoreCase(targetWords[i])) {
                correctWords++;
                correctKeystrokes += typedWords[i].length();
            } else {
                incorrectWords++;
                wrongKeystrokes += typedWords[i].length();
                mistypedWords.add(targetWords[i]);
            }
        }
        // For extra typed words
        if (typedWords.length > targetWords.length) {
            for (int i = targetWords.length; i < typedWords.length; i++) {
                incorrectWords++;
                wrongKeystrokes += typedWords[i].length();
                mistypedWords.add(typedWords[i]);
            }
        }
        // For missed words
        if (typedWords.length < targetWords.length) {
            for (int i = typedWords.length; i < targetWords.length; i++) {
                incorrectWords++;
                mistypedWords.add(targetWords[i]);
            }
        }
        // Metrics
        wordAccuracy = totalWordsAttempted == 0 ? 0 : (correctWords * 100.0 / totalWordsAttempted);
        overallAccuracy = (correctKeystrokes + wrongKeystrokes) == 0 ? 0
                : (correctKeystrokes * 100.0 / (correctKeystrokes + wrongKeystrokes));
        int elapsed = elapsedSeconds == 0 ? 1 : elapsedSeconds;
        netWpm = (int) ((correctWords) / (elapsed / 60.0));
        updateStats();
        showNextSentence();
    }

    private void updateStats() {
        remainingLabel.setText("Time: " + remainingSeconds + "s");
        wpmLabel.setText("WPM: " + Math.max(netWpm, 0));
        accuracyLabel.setText(String.format("Accuracy: %.1f%%", overallAccuracy));
        correctWordsLabel.setText("Score: " + correctWords);
    }

    private void endGame() {
        running = false;
        inputPane.setEnabled(false);
        if (timer != null)
            timer.cancel();
        updateStats();
        // Motivating summary
        String summary = String.format(
                "<html><h2>Great job!</h2>" +
                        "<b>WPM:</b> %d<br>" +
                        "<b>Accuracy:</b> %.1f%%<br>" +
                        "<b>Score (Correct Words):</b> %d<br>" +
                        "<br>Keep practicing to beat your high score!</html>",
                Math.max(netWpm, 0), overallAccuracy, correctWords);
        JOptionPane.showMessageDialog(this, summary, "Test Summary", JOptionPane.INFORMATION_MESSAGE);
        resultLabel.setText("Test Complete! See summary.");
        leaderboard.add(String.format("WPM: %d, Accuracy: %.1f%%", Math.max(netWpm, 0), overallAccuracy));
    }

    // Custom UI for oval button
    static class RoundedButtonUI extends javax.swing.plaf.basic.BasicButtonUI {
        @Override
        public void installUI(JComponent c) {
            super.installUI(c);
            c.setOpaque(false);
            c.setBorder(BorderFactory.createEmptyBorder(15, 40, 15, 40));
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            AbstractButton b = (AbstractButton) c;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(b.getModel().isPressed() ? new Color(56, 142, 60) : b.getBackground());
            g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), 60, 60);
            super.paint(g2, c);
            g2.dispose();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            TypingSpeedTester game = new TypingSpeedTester();
            game.setVisible(true);
        });
    }
}
