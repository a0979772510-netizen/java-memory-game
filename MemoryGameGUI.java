package ex01;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 1. 難度列舉 (Enum)
 * 封裝每個難度的名稱、棋盤行列數、視窗大小以及回合數獎勵的基準步數。
 */
enum Difficulty {
    EASY("簡單 (4x4)", 4, 4, 680, 560, 15),
    MEDIUM("中等 (4x6)", 4, 6, 720, 560, 24),
    HARD("困難 (6x6)", 6, 6, 720, 740, 36);

    private final String displayName;     // 顯示於下拉選單與對話框的文字
    private final int rows;               // 牌桌列數
    private final int cols;               // 牌桌行數
    private final int windowWidth;        // 對應視窗寬度（確保工具列不換行）
    private final int windowHeight;       // 對應視窗高度
    private final int targetAttempts;     // 目標基準步數（低於此步數可獲得額外加分）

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
    public int getTotalPairs() { return (rows * cols) / 2; } // 計算總配對數
    public int getWindowWidth() { return windowWidth; }
    public int getWindowHeight() { return windowHeight; }
    public int getTargetAttempts() { return targetAttempts; }

    /**
     * 計算回合數獎勵分
     * @param actualAttempts 玩家實際使用的總步數
     * @return 每少於目標步數 1 步 +10 分，若超過目標步數則為 0 分
     */
    public int calculateAttemptsBonus(int actualAttempts) {
        return Math.max(0, (targetAttempts - actualAttempts) * 10);
    }

    @Override
    public String toString() { return displayName; }
}

/**
 * 2. 成績紀錄類別 (ScoreRecord)
 * 實作 Comparable 介面，定義排行榜的排序規則，並提供 CSV 序列化／反序列化方法。
 */
class ScoreRecord implements Comparable<ScoreRecord> {
    private final String playerName;
    private final Difficulty difficulty;
    private final int score;
    private final int attempts;
    private final long timestamp; // 紀錄建立時間（毫秒），用於同分同回合時排序

    // 建構子：給「新破關紀錄」使用，自動記錄當下系統時間
    public ScoreRecord(String playerName, Difficulty difficulty, int score, int attempts) {
        this(playerName, difficulty, score, attempts, System.currentTimeMillis());
    }

    // 建構子：給「從 CSV 讀回舊紀錄」使用，保留原本的時間戳記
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

    /**
     * 排行榜排序規則：
     * 1. 分數高者優先（降冪）
     * 2. 分數相同時，步數少者優先（升冪）
     * 3. 步數也相同時，時間新者優先（降冪，最新紀錄排最上面）
     */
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

    // 將物件轉換為 CSV 格式字串（避免玩家名稱包含逗號破壞格式）
    public String toCsvLine() {
        return playerName.replace(",", " ") + "," + difficulty.name() + "," + score + "," + attempts + "," + timestamp;
    }

    // 從 CSV 字串還原為 ScoreRecord 物件（相容缺少 timestamp 的舊版 4 欄格式）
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
            return null; // 若該行資料格式損毀則忽略
        }
    }
}

/**
 * 3. 排行榜管理類別 (LeaderboardManager)
 * 負責排行榜紀錄的讀取、新增、排序篩選、清除與本地 CSV 存檔。
 */
class LeaderboardManager {
    private static final String FILE_NAME = "leaderboard.csv";
    private final List<ScoreRecord> records = new ArrayList<>();

    public LeaderboardManager() {
        loadFromFile(); // 初始化時自動讀取既有紀錄
    }

    // 新增一筆成績，重新排序後立即寫入檔案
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

    // 取得指定難度的前 N 名紀錄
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

    // 從 leaderboard.csv 載入紀錄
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

    // 將目前所有紀錄覆寫至 leaderboard.csv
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

/**
 * 4. 抽象卡片父類別 (Abstract Class)
 * 繼承自 JButton，封裝卡片共同狀態（符號、翻面、配對完成），
 * 並透過抽象方法實現子類別的多型行為。
 */
abstract class CardButton extends JButton {
    protected final String symbol;   // 卡片正面符號
    protected boolean isFaceUp;      // 是否翻開
    protected boolean isMatched;     // 是否已配對消除

    private static final Color BACK_COLOR = new Color(70, 130, 180); // 背面鋼藍色
    private static final Color FRONT_COLOR = Color.WHITE;            // 正面白色

    public CardButton(String symbol) {
        this.symbol = symbol;
        this.isFaceUp = false;
        this.isMatched = false;

        setFont(new Font("Microsoft JhengHei", Font.BOLD, 24));
        setFocusPainted(false); // 移除按鈕點擊時的虛線框
        updateAppearance();
    }

    public String getSymbol() { return symbol; }
    public boolean isFaceUp() { return isFaceUp; }
    public boolean isMatched() { return isMatched; }

    // 翻開卡片
    public void flipUp() {
        this.isFaceUp = true;
        updateAppearance();
    }

    // 蓋回卡片
    public void flipDown() {
        this.isFaceUp = false;
        updateAppearance();
    }

    // 標記為已配對完成並停用點擊
    public void setMatched() {
        this.isMatched = true;
        this.isFaceUp = true;
        setEnabled(false);
        updateAppearance();
    }

    // --- 以下為抽象方法，交由子類別實作（多型 Polymorphism） ---
    protected abstract Color getMatchedColor();      // 配對成功後的背景顏色
    public abstract void onMatch(MemoryGameGUI game);// 配對成功時觸發的效果
    public abstract boolean countsTowardWin();       // 是否計入過關進度

    // 依據目前卡片狀態更新按鈕文字與配色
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

// 4-1. 一般字牌：+10 分，計入過關進度
class NormalCard extends CardButton {
    public NormalCard(String symbol) { super(symbol); }

    @Override
    protected Color getMatchedColor() { return new Color(220, 220, 220); } // 淺灰色

    @Override
    public void onMatch(MemoryGameGUI game) {
        game.addScore(10);
        game.setStatusMessage("配對成功！字牌 [" + symbol + "] +10 分");
    }

    @Override
    public boolean countsTowardWin() { return true; }
}

// 4-2. 加分牌 (Bonus)：+50 分，不計入過關進度
class BonusCard extends CardButton {
    public BonusCard(String symbol) { super(symbol); }

    @Override
    protected Color getMatchedColor() { return new Color(255, 223, 100); } // 金黃色

    @Override
    public void onMatch(MemoryGameGUI game) {
        game.addScore(50);
        game.setStatusMessage("太棒了！翻到加分牌 [" + symbol + "]，大賺 +50 分！");
    }

    @Override
    public boolean countsTowardWin() { return false; }
}

// 4-3. 炸彈牌 (Bomb)：-30 分並彈出警告，不計入過關進度
class BombCard extends CardButton {
    public BombCard(String symbol) { super(symbol); }

    @Override
    protected Color getMatchedColor() { return new Color(255, 160, 160); } // 淡紅色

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

/**
 * 5. 牌組工廠類別 (Simple Factory Pattern)
 * 依據難度與是否啟用特殊牌，集中負責建立並洗勻一整副卡片。
 */
class CardFactory {
    // 最多支援到 6x6 (18 對) 以上所需之英文字母符號
    private static final String[] NORMAL_SYMBOLS = {
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L",
        "M", "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X"
    };

    public static List<CardButton> createDeck(Difficulty difficulty, boolean enableSpecialCards) {
        int totalPairs = difficulty.getTotalPairs();
        List<CardButton> deck = new ArrayList<>();
        int specialPairs = 0;

        // 若開啟特殊牌模式，加入加分牌與炸彈牌
        if (enableSpecialCards) {
            deck.add(new BonusCard("★"));
            deck.add(new BonusCard("★"));
            deck.add(new BombCard("爆"));
            deck.add(new BombCard("爆"));
            specialPairs = 2;

            // 困難模式額外增加一組炸彈牌提高挑戰性
            if (difficulty == Difficulty.HARD) {
                deck.add(new BombCard("雷"));
                deck.add(new BombCard("雷"));
                specialPairs = 3;
            }
        }

        // 剩餘配對數全部填入一般英文字牌
        int normalPairs = totalPairs - specialPairs;
        for (int i = 0; i < normalPairs; i++) {
            String symbol = NORMAL_SYMBOLS[i];
            deck.add(new NormalCard(symbol));
            deck.add(new NormalCard(symbol));
        }

        Collections.shuffle(deck); // 隨機洗牌
        return deck;
    }
}

/**
 * 6. 遊戲主視窗類別 (MemoryGameGUI)
 * 整合 Swing 介面、遊戲狀態機、翻牌判定與計時器控制。
 */
public class MemoryGameGUI extends JFrame {
    private Difficulty currentDifficulty;
    private boolean enableSpecialCards = true;

    private final LeaderboardManager leaderboardManager;
    private final JPanel boardPanel;
    private final JLabel statusLabel;
    private final JLabel scoreLabel;
    private final JComboBox<Difficulty> difficultyBox;
    private final JCheckBox specialCardCheckBox;

    // 遊戲回合狀態變數
    private CardButton firstCard = null;  // 當前回合翻開的第一張牌
    private CardButton secondCard = null; // 當前回合翻開的第二張牌
    private boolean isChecking = false;   // 防止玩家在蓋牌動畫期間連點第三張牌
    private Timer flipBackTimer;          // 配對失敗後延遲蓋回的計時器

    // 分數與進度變數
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

        // --- 上方工具列區塊 ---
        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 0, 15));

        // 緊湊水平間距 (5px)，避免按鈕在小視窗寬度下被擠出畫面
        JPanel controlBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        JLabel diffLabel = new JLabel("難度：");
        diffLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));

        // 特殊牌開關（先於 difficultyBox 初始化，避免監聽器發生 NullPointerException）
        specialCardCheckBox = new JCheckBox("啟用特殊牌", true);
        specialCardCheckBox.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        specialCardCheckBox.setFocusPainted(false);
        specialCardCheckBox.addActionListener(e ->
            startNewGame(currentDifficulty, specialCardCheckBox.isSelected())
        );

        // 難度選擇下拉選單
        difficultyBox = new JComboBox<>(Difficulty.values());
        difficultyBox.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 14));
        difficultyBox.addActionListener(e -> {
            Difficulty selected = (Difficulty) difficultyBox.getSelectedItem();
            if (selected != null) {
                startNewGame(selected, specialCardCheckBox.isSelected());
            }
        });

        // 功能按鈕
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

        // 第二排：分數與字牌進度顯示列
        JPanel infoBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 2));
        scoreLabel = new JLabel("分數：0  |  步數：0  |  字牌進度：0 / 0");
        scoreLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 15));
        scoreLabel.setForeground(new Color(0, 102, 204));
        infoBar.add(scoreLabel);

        // 第三排：即時提示訊息列
        statusLabel = new JLabel("", SwingConstants.CENTER);
        statusLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));

        topPanel.add(controlBar, BorderLayout.NORTH);
        topPanel.add(infoBar, BorderLayout.CENTER);
        topPanel.add(statusLabel, BorderLayout.SOUTH);
        add(topPanel, BorderLayout.NORTH);

        // --- 中間牌桌區域 ---
        boardPanel = new JPanel();
        boardPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 15, 15));
        add(boardPanel, BorderLayout.CENTER);

        startNewGame(currentDifficulty, enableSpecialCards);
    }

    // 顯示遊戲規則說明視窗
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

    // 顯示指定難度的 Top 10 排行榜視窗（含清除功能）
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

        // 建立唯讀表格模型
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

        // 自訂視窗底部按鈕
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

        // 若點擊「清除排行榜」(索引為 1)，跳出二次確認視窗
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

    // 供 CardButton 子類別透過多型回呼加減分
    public void addScore(int delta) {
        this.score += delta;
        updateScoreBoard();
    }

    // 供 CardButton 子類別更新上方狀態提示文字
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

    // 初始化或重新開始一局新遊戲
    private void startNewGame(Difficulty difficulty, boolean useSpecialCards) {
        // 中斷前一局尚未執行完畢的蓋牌計時器，避免重開後誤蓋新局的卡片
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

        // 重建牌桌網格
        boardPanel.removeAll();
        boardPanel.setLayout(new GridLayout(difficulty.getRows(), difficulty.getCols(), 8, 8));

        // 透過工廠取得已洗勻的牌組並掛載點擊事件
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

        // 依據難度動態調整視窗大小並置中顯示
        setSize(difficulty.getWindowWidth(), difficulty.getWindowHeight());
        setLocationRelativeTo(null);

        boardPanel.revalidate();
        boardPanel.repaint();
    }

    // 處理玩家點擊卡片事件
    private void handleCardClick(CardButton clickedCard) {
        // 若正在判定配對、或該牌已翻開／已配對完成，則忽略點擊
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

    // 檢查翻開的兩張卡片是否配對成功
    private void checkMatch() {
        if (firstCard.getSymbol().equals(secondCard.getSymbol())) {
            firstCard.setMatched();
            secondCard.setMatched();

            if (firstCard.countsTowardWin()) {
                matchedNormalPairs++;
            }

            // 呼叫多型方法執行該卡片對應的效果（加分／扣分／警告視窗）
            firstCard.onMatch(this);
            updateScoreBoard();
            resetSelection();

            // 過關判定：所有一般字牌皆已配對完成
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

                // 若玩家有輸入名稱則寫入排行榜並自動開啟排行榜視窗
                if (name != null && !name.trim().isEmpty()) {
                    leaderboardManager.addRecord(
                        new ScoreRecord(name.trim(), currentDifficulty, score, attempts)
                    );
                    showLeaderboardDialog(currentDifficulty);
                }
            }
        } else {
            // 配對失敗：暫停 0.8 秒讓玩家記住位置後自動蓋回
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

    // 重置本回合的翻牌暫存與鎖定狀態
    private void resetSelection() {
        firstCard = null;
        secondCard = null;
        isChecking = false;
    }

    // 程式進入點：於 Swing 事件派發執行緒 (EDT) 中啟動介面
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new MemoryGameGUI().setVisible(true);
        });
    }
}
