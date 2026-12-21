package ex01;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// 1. 難度列舉 (Enum)：包含視窗寬度與基準步數
enum Difficulty {
    EASY("簡單 (4x4)", 4, 4, 680, 560, 15),
    MEDIUM("中等 (4x6)", 4, 6, 720, 560, 24),
    HARD("困難 (6x6)", 6, 6, 720, 740, 36);

    private final String displayName;
    private final int rows;
    private final int cols;
    private final int windowWidth;
    private final int windowHeight;
    private final int targetAttempts; // 基準步數

    Difficulty(String displayName, int rows, int cols, int windowWidth, int windowHeight, int targetAttempts) {
        this.displayName = displayName;
        this.rows = rows;
        this.cols = cols;
        this.windowWidth = windowWidth;
        this.windowHeight = windowHeight;
        this.targetAttempts = targetAttempts;
    }

    public int getRows() { return rows; }
    public int getCols() { return cols; }
    public int getTotalPairs() { return (rows * cols) / 2; }
    public int getWindowWidth() { return windowWidth; }
    public int getWindowHeight() { return windowHeight; }
    public int getTargetAttempts() { return targetAttempts; }

    // 計算回合數獎勵分（每少用 1 步 +10 分，最少為 0 分）
    public int calculateAttemptsBonus(int actualAttempts) {
        return Math.max(0, (targetAttempts - actualAttempts) * 10);
    }

    @Override
    public String toString() { return displayName; }
}

// 2. 成績紀錄類別：實作 Comparable 定義排序規則（含時間戳記）
class ScoreRecord implements Comparable<ScoreRecord> {
    private final String playerName;
    private final Difficulty difficulty;
    private final int score;
    private final int attempts;
    private final long timestamp; // 紀錄建立時間（毫秒）

    // 給「新破關紀錄」用，自動記錄當下時間
    public ScoreRecord(String playerName, Difficulty difficulty, int score, int attempts) {
        this(playerName, difficulty, score, attempts, System.currentTimeMillis());
    }

    // 給「從 CSV 讀回舊紀錄」用，保留原本的時間戳記
    public ScoreRecord(String playerName, Difficulty difficulty, int score, int attempts, long timestamp) {
        this.playerName = playerName;
        this.difficulty = difficulty;
        this.score = score;
        this.attempts = attempts;
        this.timestamp = timestamp;
    }

    public String getPlayerName() { return playerName; }
    public Difficulty getDifficulty() { return difficulty; }
    public int getScore() { return score; }
    public int getAttempts() { return attempts; }
    public long getTimestamp() { return timestamp; }

    // 排序規則：1. 分數高到低 -> 2. 步數少到多 -> 3. 時間新到舊
    @Override
    public int compareTo(ScoreRecord other) {
        if (this.score != other.score) {
            return Integer.compare(other.score, this.score);
        }
        if (this.attempts != other.attempts) {
            return Integer.compare(this.attempts, other.attempts);
        }
        return Long.compare(other.timestamp, this.timestamp);
    }

    public String toCsvLine() {
        return playerName.replace(",", " ") + "," + difficulty.name() + "," + score + "," + attempts + "," + timestamp;
    }

    public static ScoreRecord fromCsvLine(String line) {
        String[] parts = line.split(",");
        if (parts.length < 4) return null;
        try {
            String name = parts[0];
            Difficulty diff = Difficulty.valueOf(parts[1]);
            int sc = Integer.parseInt(parts[2]);
            int att = Integer.parseInt(parts[3]);
            long ts = (parts.length >= 5) ? Long.parseLong(parts[4]) : 0L;
            return new ScoreRecord(name, diff, sc, att, ts);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

// 3. 排行榜管理類別：負責讀寫檔案、排序篩選與清除紀錄
class LeaderboardManager {
    private static final String FILE_NAME = "leaderboard.csv";
    private final List<ScoreRecord> records = new ArrayList<>();

    public LeaderboardManager() {
        loadFromFile();
    }

    public void addRecord(ScoreRecord record) {
        records.add(record);
        Collections.sort(records);
        saveToFile();
    }

    // 清除指定難度的排行榜紀錄並同步存檔
    public void clearRecords(Difficulty difficulty) {
        records.removeIf(r -> r.getDifficulty() == difficulty);
        saveToFile();
    }

    public List<ScoreRecord> getTopRecords(Difficulty difficulty, int limit) {
        List<ScoreRecord> filtered = new ArrayList<>();
        for (ScoreRecord r : records) {
            if (r.getDifficulty() == difficulty) {
                filtered.add(r);
            }
        }
        Collections.sort(filtered);
        if (filtered.size() > limit) {
            return filtered.subList(0, limit);
        }
        return filtered;
    }

    private void loadFromFile() {
        File file = new File(FILE_NAME);
        if (!file.exists()) return;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                ScoreRecord record = ScoreRecord.fromCsvLine(line.trim());
                if (record != null) {
                    records.add(record);
                }
            }
        } catch (IOException e) {
            System.err.println("讀取排行榜失敗：" + e.getMessage());
        }
    }

    private void saveToFile() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(FILE_NAME))) {
            for (ScoreRecord r : records) {
                pw.println(r.toCsvLine());
            }
        } catch (IOException e) {
            System.err.println("儲存排行榜失敗：" + e.getMessage());
        }
    }
}

// 4. 抽象卡片父類別 (Abstract Class)
abstract class CardButton extends JButton {
    protected final String symbol;
    protected boolean isFaceUp;
    protected boolean isMatched;

    private static final Color BACK_COLOR = new Color(70, 130, 180);
    private static final Color FRONT_COLOR = Color.WHITE;

    public CardButton(String symbol) {
        this.symbol = symbol;
        this.isFaceUp = false;
        this.isMatched = false;

        setFont(new Font("Microsoft JhengHei", Font.BOLD, 24));
        setFocusPainted(false);
        updateAppearance();
    }

    public String getSymbol() { return symbol; }
    public boolean isFaceUp() { return isFaceUp; }
    public boolean isMatched() { return isMatched; }

    public void flipUp() {
        this.isFaceUp = true;
        updateAppearance();
    }

    public void flipDown() {
        this.isFaceUp = false;
        updateAppearance();
    }

    public void setMatched() {
        this.isMatched = true;
        this.isFaceUp = true;
        setEnabled(false);
        updateAppearance();
    }

    protected abstract Color getMatchedColor();
    public abstract void onMatch(MemoryGameGUI game);
    public abstract boolean countsTowardWin();

    private void updateAppearance() {
        if (isMatched) {
            setText(symbol);
            setBackground(getMatchedColor());
        } else if (isFaceUp) {
            setText(symbol);
            setBackground(FRONT_COLOR);
            setForeground(Color.DARK_GRAY);
        } else {
            setText("?");
            setForeground(Color.WHITE);
            setBackground(BACK_COLOR);
        }
    }
}

// 4-1. 一般字牌
class NormalCard extends CardButton {
    public NormalCard(String symbol) { super(symbol); }

    @Override
    protected Color getMatchedColor() { return new Color(220, 220, 220); }

    @Override
    public void onMatch(MemoryGameGUI game) {
        game.addScore(10);
        game.setStatusMessage("配對成功！字牌 [" + symbol + "] +10 分");
    }

    @Override
    public boolean countsTowardWin() { return true; }
}

// 4-2. 加分牌 (Bonus)
class BonusCard extends CardButton {
    public BonusCard(String symbol) { super(symbol); }

    @Override
    protected Color getMatchedColor() { return new Color(255, 223, 100); }

    @Override
    public void onMatch(MemoryGameGUI game) {
        game.addScore(50);
        game.setStatusMessage("太棒了！翻到加分牌 [" + symbol + "]，大賺 +50 分！");
    }

    @Override
    public boolean countsTowardWin() { return false; }
}

// 4-3. 炸彈牌 (Bomb)
class BombCard extends CardButton {
    public BombCard(String symbol) { super(symbol); }

    @Override
    protected Color getMatchedColor() { return new Color(255, 160, 160); }

    @Override
    public void onMatch(MemoryGameGUI game) {
        game.addScore(-30);
        game.setStatusMessage("碰！踩到炸彈牌 [" + symbol + "]，倒扣 -30 分！");
        JOptionPane.showMessageDialog(
            game,
            "警告！你配對到了炸彈牌 " + symbol + "，分數倒扣 30 分！",
            "踩到炸彈",
            JOptionPane.WARNING_MESSAGE
        );
    }

    @Override
    public boolean countsTowardWin() { return false; }
}

// 5. 牌組工廠類別 (Simple Factory)
class CardFactory {
    private static final String[] NORMAL_SYMBOLS = {
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L",
        "M", "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X"
    };

    public static List<CardButton> createDeck(Difficulty difficulty, boolean enableSpecialCards) {
        int totalPairs = difficulty.getTotalPairs();
        List<CardButton> deck = new ArrayList<>();
        int specialPairs = 0;

        if (enableSpecialCards) {
            deck.add(new BonusCard("★"));
            deck.add(new BonusCard("★"));
            deck.add(new BombCard("爆"));
            deck.add(new BombCard("爆"));
            specialPairs = 2;

            if (difficulty == Difficulty.HARD) {
                deck.add(new BombCard("雷"));
                deck.add(new BombCard("雷"));
                specialPairs = 3;
            }
        }

        int normalPairs = totalPairs - specialPairs;
        for (int i = 0; i < normalPairs; i++) {
            String symbol = NORMAL_SYMBOLS[i];
            deck.add(new NormalCard(symbol));
            deck.add(new NormalCard(symbol));
        }

        Collections.shuffle(deck);
        return deck;
    }
}

// 6. 遊戲主視窗類別
public class MemoryGameGUI extends JFrame {
    private Difficulty currentDifficulty;
    private boolean enableSpecialCards = true;

    private final LeaderboardManager leaderboardManager;
    private final JPanel boardPanel;
    private final JLabel statusLabel;
    private final JLabel scoreLabel;
    private final JComboBox<Difficulty> difficultyBox;
    private final JCheckBox specialCardCheckBox;

    private CardButton firstCard = null;
    private CardButton secondCard = null;
    private boolean isChecking = false;
    private Timer flipBackTimer;

    private int attempts = 0;
    private int score = 0;
    private int matchedNormalPairs = 0;
    private int totalNormalPairs = 0;

    public MemoryGameGUI() {
        this.currentDifficulty = Difficulty.EASY;
        this.leaderboardManager = new LeaderboardManager();

        setTitle("Java OOP 翻牌配對遊戲");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        // 上方工具列
        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 0, 15));

        JPanel controlBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        JLabel diffLabel = new JLabel("難度：");
        diffLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));

        // 先初始化 specialCardCheckBox
        specialCardCheckBox = new JCheckBox("啟用特殊牌", true);
        specialCardCheckBox.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        specialCardCheckBox.setFocusPainted(false);
        specialCardCheckBox.addActionListener(e ->
            startNewGame(currentDifficulty, specialCardCheckBox.isSelected())
        );

        difficultyBox = new JComboBox<>(Difficulty.values());
        difficultyBox.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        difficultyBox.addActionListener(e -> {
            Difficulty selected = (Difficulty) difficultyBox.getSelectedItem();
            if (selected != null) {
                startNewGame(selected, specialCardCheckBox.isSelected());
            }
        });

        JButton restartBtn = new JButton("重新開始");
        restartBtn.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        restartBtn.addActionListener(e ->
            startNewGame(currentDifficulty, specialCardCheckBox.isSelected())
        );

        JButton leaderboardBtn = new JButton("排行榜");
        leaderboardBtn.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        leaderboardBtn.addActionListener(e -> showLeaderboardDialog(currentDifficulty));

        JButton rulesBtn = new JButton("規則說明");
        rulesBtn.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        rulesBtn.addActionListener(e -> showRulesDialog());

        controlBar.add(diffLabel);
        controlBar.add(difficultyBox);
        controlBar.add(specialCardCheckBox);
        controlBar.add(restartBtn);
        controlBar.add(leaderboardBtn);
        controlBar.add(rulesBtn);

        // 第二排分數與進度列
        JPanel infoBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 2));
        scoreLabel = new JLabel("分數：0  |  步數：0  |  字牌進度：0 / 0");
        scoreLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 15));
        scoreLabel.setForeground(new Color(0, 102, 204));
        infoBar.add(scoreLabel);

        statusLabel = new JLabel("", SwingConstants.CENTER);
        statusLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));

        topPanel.add(controlBar, BorderLayout.NORTH);
        topPanel.add(infoBar, BorderLayout.CENTER);
        topPanel.add(statusLabel, BorderLayout.SOUTH);
        add(topPanel, BorderLayout.NORTH);

        // 中間牌桌區域
        boardPanel = new JPanel();
        boardPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 15, 15));
        add(boardPanel, BorderLayout.CENTER);

        startNewGame(currentDifficulty, enableSpecialCards);
    }

    private void showRulesDialog() {
        String rules =
            "【遊戲目標】\n" +
            "翻開兩張相同的卡片進行配對消除。\n" +
            "只要將場上所有的「英文字牌」配對完成，遊戲即結束過關！\n" +
            "（特殊牌不需全部翻完）\n\n" +
            "【計分與特殊牌說明】（可於上方勾選開啟或關閉）\n" +
            "• 一般字牌 (A, B, C...)：配對成功 +10 分（計入過關進度）\n" +
            "• 加分牌 (★)：配對成功 +50 分（不計入過關進度）\n" +
            "• 炸彈牌 (爆 / 雷)：配對成功 -30 分（不計入過關進度，請避開！）\n\n" +
            "【回合數獎勵】\n" +
            "• 過關時若步數低於目標步數，每少 1 步額外 +10 分！\n" +
            "  （簡單目標 15 步 / 中等目標 24 步 / 困難目標 36 步）\n\n" +
            "【排行榜規則】\n" +
            "• 依照「分數高 → 低」排序；同分則「步數少 → 多」優先；\n" +
            "  若分數與步數皆相同，則「最新紀錄」排在最上面。\n" +
            "• 紀錄會自動儲存於同目錄下的 leaderboard.csv。";

        JOptionPane.showMessageDialog(this, rules, "遊戲規則說明", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showLeaderboardDialog(Difficulty difficulty) {
        List<ScoreRecord> topList = leaderboardManager.getTopRecords(difficulty, 10);

        if (topList.isEmpty()) {
            JOptionPane.showMessageDialog(
                this,
                "[" + difficulty + "] 目前還沒有任何過關紀錄，快來挑戰成為第一名！",
                "排行榜 - " + difficulty,
                JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        String[] columns = {"名次", "玩家名稱", "分數", "步數"};
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        for (int i = 0; i < topList.size(); i++) {
            ScoreRecord r = topList.get(i);
            model.addRow(new Object[]{i + 1, r.getPlayerName(), r.getScore(), r.getAttempts()});
        }

        JTable table = new JTable(model);
        table.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        table.setRowHeight(24);
        table.getTableHeader().setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setPreferredSize(new Dimension(360, 220));

        Object[] options = {"關閉", "清除排行榜"};
        int choice = JOptionPane.showOptionDialog(
            this,
            scrollPane,
            "排行榜 Top 10 - " + difficulty,
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            options,
            options[0]
        );

        if (choice == 1) {
            int confirm = JOptionPane.showConfirmDialog(
                this,
                "確定要清除 [" + difficulty + "] 的所有排行榜紀錄嗎？\n此動作無法復原！",
                "確認清除",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
            );

            if (confirm == JOptionPane.YES_OPTION) {
                leaderboardManager.clearRecords(difficulty);
                JOptionPane.showMessageDialog(
                    this,
                    "已清除 [" + difficulty + "] 的排行榜紀錄。",
                    "清除完成",
                    JOptionPane.INFORMATION_MESSAGE
                );
            }
        }
    }

    public void addScore(int delta) {
        this.score += delta;
        updateScoreBoard();
    }

    public void setStatusMessage(String msg) {
        statusLabel.setText(msg);
    }

    private void updateScoreBoard() {
        scoreLabel.setText(
            "分數：" + score +
            "  |  步數：" + attempts +
            "  |  字牌進度：" + matchedNormalPairs + " / " + totalNormalPairs
        );
    }

    private void startNewGame(Difficulty difficulty, boolean useSpecialCards) {
        if (flipBackTimer != null && flipBackTimer.isRunning()) {
            flipBackTimer.stop();
        }

        this.currentDifficulty = difficulty;
        this.enableSpecialCards = useSpecialCards;
        this.attempts = 0;
        this.score = 0;
        this.matchedNormalPairs = 0;
        this.totalNormalPairs = 0;
        resetSelection();

        boardPanel.removeAll();
        boardPanel.setLayout(new GridLayout(difficulty.getRows(), difficulty.getCols(), 8, 8));

        List<CardButton> deck = CardFactory.createDeck(difficulty, useSpecialCards);
        int normalCardCount = 0;
        for (CardButton card : deck) {
            if (card.countsTowardWin()) {
                normalCardCount++;
            }
            card.addActionListener(e -> handleCardClick(card));
            boardPanel.add(card);
        }
        this.totalNormalPairs = normalCardCount / 2;

        updateScoreBoard();
        if (useSpecialCards) {
            setStatusMessage("特殊牌已啟用：只要翻完所有英文字牌即可過關！");
        } else {
            setStatusMessage("純字牌模式：請配對所有英文字牌過關！");
        }

        setSize(difficulty.getWindowWidth(), difficulty.getWindowHeight());
        setLocationRelativeTo(null);

        boardPanel.revalidate();
        boardPanel.repaint();
    }

    private void handleCardClick(CardButton clickedCard) {
        if (isChecking || clickedCard.isFaceUp() || clickedCard.isMatched()) {
            return;
        }

        clickedCard.flipUp();

        if (firstCard == null) {
            firstCard = clickedCard;
        } else {
            secondCard = clickedCard;
            attempts++;
            isChecking = true;
            checkMatch();
        }
    }

    private void checkMatch() {
        if (firstCard.getSymbol().equals(secondCard.getSymbol())) {
            firstCard.setMatched();
            secondCard.setMatched();

            if (firstCard.countsTowardWin()) {
                matchedNormalPairs++;
            }

            firstCard.onMatch(this);
            updateScoreBoard();
            resetSelection();

            if (matchedNormalPairs == totalNormalPairs) {
                int bonus = currentDifficulty.calculateAttemptsBonus(attempts);
                int baseScore = score;
                addScore(bonus);

                setStatusMessage("所有字牌已消除！恭喜過關！最終分數：" + score + " 分");

                String name = JOptionPane.showInputDialog(
                    this,
                    "恭喜完成 [" + currentDifficulty + "] 挑戰！\n" +
                    "基礎分數：" + baseScore + " 分\n" +
                    "回合獎勵：+" + bonus + " 分（步數：" + attempts + " / 目標：" + currentDifficulty.getTargetAttempts() + "）\n" +
                    "最終總分：" + score + " 分\n\n" +
                    "請輸入您的名字以登上排行榜：",
                    "遊戲結束 - 登錄成績",
                    JOptionPane.QUESTION_MESSAGE
                );

                if (name != null && !name.trim().isEmpty()) {
                    leaderboardManager.addRecord(
                        new ScoreRecord(name.trim(), currentDifficulty, score, attempts)
                    );
                    showLeaderboardDialog(currentDifficulty);
                }
            }
        } else {
            updateScoreBoard();
            setStatusMessage("配對失敗，即將蓋回...");
            flipBackTimer = new Timer(800, e -> {
                firstCard.flipDown();
                secondCard.flipDown();
                resetSelection();
                setStatusMessage("請點選兩張卡片進行配對");
            });
            flipBackTimer.setRepeats(false);
            flipBackTimer.start();
        }
    }

    private void resetSelection() {
        firstCard = null;
        secondCard = null;
        isChecking = false;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new MemoryGameGUI().setVisible(true);
        });
    }
}