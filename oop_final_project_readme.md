# Java OOP 翻牌配對遊戲 (Memory Card Game)

這是一個使用 **Java Swing** 開發的翻牌配對遊戲，為物件導向程式設計（OOP）課程期末專案。遊戲結合了難度選擇、特殊牌組（加分牌 / 炸彈牌）、回合數獎勵加分、重新洗牌機制，以及支援本地 CSV 讀寫的 Top 10 排行榜系統。

---

## ✨ 專案特色與功能

- **多難度模式 (`Difficulty` Enum)**
  - **簡單 (4×4)**：8 對卡片｜視窗寬度 680px｜目標步數 15 步
  - **中等 (4×6)**：12 對卡片｜視窗寬度 720px｜目標步數 24 步
  - **困難 (6×6)**：18 對卡片｜視窗寬度 720px｜目標步數 36 步
- **多型特殊牌與選配機制 (`CardButton` & `CardFactory`)**
  - 可透過介面右上角「啟用特殊牌」核取方塊自由切換純字牌模式或特殊牌模式。
  - **一般字牌 (`A`~`X`)**：配對成功 **+10 分**，計入過關進度。
  - **加分牌 (`★`)**：配對成功 **+50 分**，不計入過關進度。
  - **炸彈牌 (`爆` / `雷`)**：配對成功 **-30 分**並跳出警告視窗，不計入過關進度（困難模式會額外增加一組炸彈牌）。
  - **過關條件**：只要將場上所有**一般英文字牌**配對完成即可過關，無需翻完所有特殊牌。
- **回合數動態獎勵**
  - 過關時若實際步數低於該難度的目標步數（15 / 24 / 36），**每少用 1 步額外 +10 分**（最少 0 分）。
- **重新開始與洗牌保護**
  - 按下「重新開始」會立即中斷進行中的蓋牌倒數計時器（`flipBackTimer`），重置分數與步數並重新洗牌開新局。
- **本地排行榜系統 (`LeaderboardManager` & `ScoreRecord`)**
  - 成績自動儲存於同目錄下的 `leaderboard.csv`，重開程式紀錄依然保留。
  - **排序規則**：依序比較 **分數高 → 低** ＞ **步數少 → 多** ＞ **時間新 → 舊**（同分同回合數時，最新紀錄排在最上方）。
  - 顯示各難度 **Top 10**，並於排行榜視窗內建「**清除排行榜**」按鈕（僅清除目前難度，附帶二次確認提示）。
- **規則說明視窗**
  - 內建完整計分、特殊牌效果與回合獎勵說明視窗。

---

## 🏗️ 系統架構與 UML 類別圖

本專案運用 **抽象類別、繼承、多型、列舉、簡單工廠模式（Simple Factory）** 以及 **`Comparable` 介面** 進行設計：

```mermaid
classDiagram
    class MemoryGameGUI {
        -Difficulty currentDifficulty
        -boolean enableSpecialCards
        -LeaderboardManager leaderboardManager
        -CardButton firstCard
        -CardButton secondCard
        -Timer flipBackTimer
        -int attempts
        -int score
        -int matchedNormalPairs
        -int totalNormalPairs
        +addScore(int delta)
        +setStatusMessage(String msg)
        -startNewGame(Difficulty, boolean)
        -handleCardClick(CardButton)
        -checkMatch()
        -showLeaderboardDialog(Difficulty)
        -showRulesDialog()
    }

    class Difficulty {
        <<enumeration>>
        EASY
        MEDIUM
        HARD
        -String displayName
        -int rows
        -int cols
        -int windowWidth
        -int windowHeight
        -int targetAttempts
        +getTotalPairs() int
        +calculateAttemptsBonus(int) int
    }

    class CardButton {
        <<abstract>>
        #String symbol
        #boolean isFaceUp
        #boolean isMatched
        +flipUp()
        +flipDown()
        +setMatched()
        #getMatchedColor()* Color
        +onMatch(MemoryGameGUI)*
        +countsTowardWin()* boolean
    }

    class NormalCard {
        #getMatchedColor() Color
        +onMatch(MemoryGameGUI)
        +countsTowardWin() boolean
    }

    class BonusCard {
        #getMatchedColor() Color
        +onMatch(MemoryGameGUI)
        +countsTowardWin() boolean
    }

    class BombCard {
        #getMatchedColor() Color
        +onMatch(MemoryGameGUI)
        +countsTowardWin() boolean
    }

    class CardFactory {
        +createDeck(Difficulty, boolean)$ List~CardButton~
    }

    class LeaderboardManager {
        -List~ScoreRecord~ records
        +addRecord(ScoreRecord)
        +clearRecords(Difficulty)
        +getTopRecords(Difficulty, int) List~ScoreRecord~
        -loadFromFile()
        -saveToFile()
    }

    class ScoreRecord {
        -String playerName
        -Difficulty difficulty
        -int score
        -int attempts
        -long timestamp
        +compareTo(ScoreRecord) int
        +toCsvLine() String
        +fromCsvLine(String)$ ScoreRecord
    }

    %% 類別關係
    CardButton <|-- NormalCard : 繼承
    CardButton <|-- BonusCard : 繼承
    CardButton <|-- BombCard : 繼承

    MemoryGameGUI *-- LeaderboardManager : 組合
    MemoryGameGUI o-- CardButton : 管理盤面
    MemoryGameGUI --> Difficulty : 使用
    MemoryGameGUI ..> CardFactory : 依賴 (取得牌組)

    CardFactory ..> CardButton : 建立 (多型)
    CardFactory ..> Difficulty : 讀取規格

    LeaderboardManager o-- ScoreRecord : 維護紀錄
    ScoreRecord --> Difficulty : 記錄難度
```

---

## 🛠️ 開發環境與執行方式

### 需求環境
- **JDK 8** 或以上版本（無須任何第三方外部函式庫）
- 支援 IDE（如 Eclipse、IntelliJ IDEA、VS Code）或直接使用終端機指令編譯執行

### 使用終端機編譯與執行
```bash
# 編譯（建議加上 -encoding UTF-8 避免中文亂碼）
javac -encoding UTF-8 MemoryGameGUI.java

# 執行遊戲
java MemoryGameGUI
```

---

## 📂 專案檔案與資料格式

- `MemoryGameGUI.java`：主程式原始碼（包含難度設定、卡片類別階層、牌組工廠、排行榜管理與 Swing GUI）
- `leaderboard.csv`：遊戲過關後自動產生的排行榜紀錄檔（未列入版控）
  - 格式：`玩家名稱,難度代碼,分數,步數,時間戳記(毫秒)`
  - 範例：`Alice,EASY,150,12,1713600000000`
  - 向上相容舊版 4 欄位格式（缺少時間戳記時預設為 `0`）。

---

## 📸 遊戲截圖

### 遊戲主畫面（簡單 4x4）
![遊戲主畫面](screenshots/main.png)

### 翻牌配對進行中
![遊戲進行中](screenshots/playing.png)

### Top 10 排行榜
![排行榜](screenshots/leaderboard.png)
---

## 👤 作者與課程資訊

- **課程名稱**：物件導向程式設計 (Object-Oriented Programming)
- **作者**：（請填寫姓名 / 學號）
