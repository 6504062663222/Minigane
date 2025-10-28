import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.*;

abstract class GameObject {
    int x, y, size;
    public GameObject(int x, int y, int size) { this.x = x; this.y = y; this.size = size; }
    public abstract void draw(Graphics g);
}

class Player extends GameObject {
    int speed;
    int gameWidth, gameHeight;
    int maxHp = 100;
    int hp;
    public Player(int x, int y, int size, int speed, int width, int height) {
        super(x, y, size);
        this.speed = speed;
        this.gameWidth = width;
        this.gameHeight = height;
        this.hp = maxHp;
    }
    public void move(int dx, int dy) {
        int newX = x + dx * speed;
        int newY = y + dy * speed;
        x = Math.max(0, Math.min(newX, gameWidth - size));
        y = Math.max(0, Math.min(newY, gameHeight - size));
    }
    public void takeDamage(int damage) { hp -= damage; if (hp < 0) hp = 0; }
    public void heal(int amount) { hp += amount; if (hp > maxHp) hp = maxHp; }
    @Override
    public void draw(Graphics g) {
        g.setColor(Color.BLUE);
        g.fillRect(x, y, size, size);
        int hpBarWidth = size;
        int hpBarHeight = 5;
        int hpBarX = x;
        int hpBarY = y - 10;
        g.setColor(Color.RED);
        g.fillRect(hpBarX, hpBarY, hpBarWidth, hpBarHeight);
        g.setColor(Color.GREEN);
        int currentHpWidth = (int)(((double)hp / maxHp) * hpBarWidth);
        g.fillRect(hpBarX, hpBarY, currentHpWidth, hpBarHeight);
        g.setColor(Color.BLACK);
        g.drawRect(hpBarX, hpBarY, hpBarWidth, hpBarHeight);
    }
}

class Bullet {
    int x, y, size = 10;
    final int BASE_SPEED = 15;
    int damage = 10;
    int dx, dy;
    double speedMultiplier;
    public Bullet(int x, int y, int dx, int dy, double speedMultiplier) {
        this.x = x; this.y = y; this.dx = dx; this.dy = dy; this.speedMultiplier = speedMultiplier;
    }
    public void update() {
        int currentSpeed = (int) (BASE_SPEED * speedMultiplier);
        x += dx * currentSpeed;
        y += dy * currentSpeed;
    }
    public void draw(Graphics g) { g.setColor(Color.YELLOW); g.fillOval(x, y, size, size); }
    public boolean isOffScreen(int width, int height) { return x < -size || x > width || y < -size || y > height; }
}

class Enemy extends GameObject {
    int speed;
    int maxHp = 30;
    int hp;
    int contactDamage = 10;
    public Enemy(int x, int y, int size, int speed) {
        super(x, y, size);
        this.speed = speed;
        this.hp = maxHp;
    }
    public void takeDamage(int damage) { hp -= damage; }
    public boolean isAlive() { return hp > 0; }
    public void update(Player player) {
        if (player.x > x) x += speed;
        if (player.x < x) x -= speed;
        if (player.y > y) y += speed;
        if (player.y < y) y -= speed;
    }
    @Override
    public void draw(Graphics g) {
        g.setColor(Color.RED);
        g.fillOval(x, y, size, size);
        int hpBarWidth = size;
        int hpBarHeight = 3;
        int hpBarX = x;
        int hpBarY = y - 5;
        g.setColor(Color.DARK_GRAY);
        g.fillRect(hpBarX, hpBarY, hpBarWidth, hpBarHeight);
        g.setColor(Color.ORANGE);
        int currentHpWidth = (int)(((double)hp / maxHp) * hpBarWidth);
        g.fillRect(hpBarX, hpBarY, currentHpWidth, hpBarHeight);
    }
}

class Item extends GameObject {
    int healAmount = 10;
    public Item(int x, int y, int size) { super(x, y, size); }
    public int checkCollision(Player player) {
        Rectangle itemRect = new Rectangle(x, y, size, size);
        Rectangle playerRect = new Rectangle(player.x, player.y, player.size, player.size);
        if (itemRect.intersects(playerRect)) return healAmount;
        return 0;
    }
    @Override
    public void draw(Graphics g) {
        g.setColor(Color.GREEN);
        g.fillRect(x + size/4, y, size/2, size);
        g.fillRect(x, y + size/4, size, size/2);
    }
}

public class MiniGame extends JPanel implements KeyListener, ActionListener, MouseListener {

    private enum GameState {
        MENU,
        PLAYING,
        HIGH_SCORE,
        GAME_OVER
    }
    private GameState gameState;

    private Rectangle playButton = new Rectangle(1920 / 2 - 150, 450, 300, 80);
    private Rectangle highScoreButton = new Rectangle(1920 / 2 - 150, 550, 300, 80);
    private Rectangle backButton = new Rectangle(1920 / 2 - 150, 700, 300, 80);

    private long highScore = 0;
    private final String HIGH_SCORE_FILE = "highscore.txt";

    private BufferedImage menuBackground;
    private BufferedImage gameBackground; //  เพิ่มตัวแปรสำหรับรูปภาพพื้นหลังเกม

    final int GAME_WIDTH = 1920;
    final int GAME_HEIGHT = 1080;
    final int TIMER_DELAY_MS = 30;
    final int TIME_TO_WIN_SECONDS = 120;
    long startTime;
    long finalTime;

    private int moveX = 0, moveY = 0;
    final int SHOOT_INTERVAL = 10;
    int shootCounter = 0;

    Player player;
    ArrayList<Enemy> enemies;
    ArrayList<Item> items;
    ArrayList<Bullet> bullets;

    Timer timer;
    boolean gameWon = false;
    int enemySpawnCounter = 0;
    int lastShootDirection = KeyEvent.VK_RIGHT;
    int currentLevel = 1;
    final double BASE_BULLET_MULTIPLIER = 1.0;
    final double SPEED_INCREASE_PER_LEVEL = 0.1;
    double bulletSpeedMultiplier = BASE_BULLET_MULTIPLIER;


    public MiniGame() {
        gameState = GameState.MENU;
        loadHighScore();
        loadImages();

        JFrame frame = new JFrame("Rogue-like Shooter");
        frame.setSize(GAME_WIDTH, GAME_HEIGHT);
        frame.setResizable(false);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.add(this);

        this.setFocusable(true);
        this.addKeyListener(this);
        this.addMouseListener(this);

        frame.setVisible(true);
        this.requestFocusInWindow();

        timer = new Timer(TIMER_DELAY_MS, this);
        timer.start();
    }

    private void loadImages() {
        try {
            // โหลดพื้นหลังเมนู
            menuBackground = ImageIO.read(new File("menu_background.png"));
            //  โหลดพื้นหลังเกม
            gameBackground = ImageIO.read(new File("game_background.png"));

        } catch (IOException e) {
            e.printStackTrace();
            System.err.println("Error loading image. Make sure 'menu_background.png' and 'game_background.png' are in the correct directory.");
            menuBackground = null;
            gameBackground = null; // หากโหลดไม่ได้ ให้เป็น null
        }
    }


    private void resetGame() {
        player = new Player(GAME_WIDTH / 2 - 15, GAME_HEIGHT / 2 - 15, 30, 5, GAME_WIDTH, GAME_HEIGHT);
        enemies = new ArrayList<>();
        items = new ArrayList<>();
        bullets = new ArrayList<>();
        enemies.add(new Enemy(GAME_WIDTH - 100, GAME_HEIGHT - 100, 30, 2));
        enemies.add(new Enemy(100, 100, 30, 3));

        moveX = 0;
        moveY = 0;
        shootCounter = 0;
        enemySpawnCounter = 0;
        lastShootDirection = KeyEvent.VK_RIGHT;
        currentLevel = 1;
        bulletSpeedMultiplier = BASE_BULLET_MULTIPLIER;
        gameWon = false;

        startTime = System.currentTimeMillis();
        gameState = GameState.PLAYING;
    }

    private void loadHighScore() {
        try (BufferedReader reader = new BufferedReader(new FileReader(HIGH_SCORE_FILE))) {
            highScore = Long.parseLong(reader.readLine());
        } catch (IOException | NumberFormatException e) {
            highScore = 0;
        }
    }

    private void saveHighScore() {
        if (finalTime > highScore) {
            highScore = finalTime;
            try (PrintWriter writer = new PrintWriter(new FileWriter(HIGH_SCORE_FILE))) {
                writer.println(highScore);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);

        switch (gameState) {
            case MENU:
                drawMenuScreen(g2d);
                break;
            case PLAYING:
                drawPlayingScreen(g2d);
                break;
            case HIGH_SCORE:
                drawHighScoreScreen(g2d);
                break;
            case GAME_OVER:
                drawGameOverScreen(g2d);
                break;
        }
    }

    private void drawMenuScreen(Graphics2D g) {
        if (menuBackground != null) {
            g.drawImage(menuBackground, 0, 0, GAME_WIDTH, GAME_HEIGHT, this);
        } else {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
        }

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 100));
        g.drawString("Rogue-like Shooter", GAME_WIDTH / 2 - 450, 300);

        g.setFont(new Font("Arial", Font.BOLD, 40));
        g.setColor(Color.LIGHT_GRAY);
        g.fill(playButton);
        g.setColor(Color.BLACK);
        g.drawString("PLAY GAME", playButton.x + 30, playButton.y + 60);

        g.setColor(Color.lightGray);
        g.fill(highScoreButton);
        g.setColor(Color.BLACK);
        g.drawString("HIGH SCORE", highScoreButton.x + 30, highScoreButton.y + 60);
    }

    private void drawHighScoreScreen(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 80));
        g.drawString("High Score", GAME_WIDTH / 2 - 250, 300);

        g.setFont(new Font("Arial", Font.PLAIN, 60));
        g.drawString("Best Time: " + formatTime(highScore), GAME_WIDTH / 2 - 250, 500);

        g.setColor(Color.GRAY);
        g.fill(backButton);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 50));
        g.drawString("Back", backButton.x + 100, backButton.y + 60);
    }

    private void drawPlayingScreen(Graphics2D g) {
        //  วาดรูปภาพพื้นหลังเกมก่อน
        if (gameBackground != null) {
            // ถ้าภาพพื้นหลังเล็กกว่าจอเกม อาจจะวาดแบบ tile (ซ้ำกัน) หรือย่อ/ขยายให้เต็ม
            // ตัวอย่างนี้เป็นการย่อ/ขยายให้เต็มจอ
            g.drawImage(gameBackground, 0, 0, GAME_WIDTH, GAME_HEIGHT, this);
        } else {
            // ถ้าโหลดไม่ได้ ใช้พื้นหลังสีดำ
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
        }

        // วาดองค์ประกอบอื่นๆ ของเกมทับบนพื้นหลัง
        for (Item item : items) { item.draw(g); }
        player.draw(g);
        for (Enemy enemy : enemies) { enemy.draw(g); }
        for (Bullet bullet : bullets) { bullet.draw(g); }

        long elapsedMillis = System.currentTimeMillis() - startTime;
        String timeString = formatTime(elapsedMillis);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 36));
        g.drawString("Time: " + timeString, 10, 40);
        g.drawString("Level: " + currentLevel, 10, 80);
    }

    private void drawGameOverScreen(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 80));

        String message = gameWon ? "YOU WIN!" : "GAME OVER!";
        g.drawString(message, GAME_WIDTH / 2 - 280, 300);

        g.setFont(new Font("Arial", Font.PLAIN, 40));
        g.drawString("Your Time: " + formatTime(finalTime), GAME_WIDTH / 2 - 180, 450);
        g.drawString("High Score: " + formatTime(highScore), GAME_WIDTH / 2 - 180, 520);
        g.drawString("Final Level: " + currentLevel, GAME_WIDTH / 2 - 120, 590);

        g.setColor(Color.RED);
        g.fill(backButton);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 40));
        g.drawString("Main Menu", backButton.x + 55, backButton.y + 55);
    }

    public void actionPerformed(ActionEvent e) {
        if (gameState == GameState.PLAYING) {
            updateGame();
        }
        repaint();
    }

    private void updateGame() {
        player.move(moveX, moveY);
        shootCounter++;
        if (shootCounter >= SHOOT_INTERVAL) {
            shoot(lastShootDirection);
            shootCounter = 0;
        }

        long elapsedMillis = System.currentTimeMillis() - startTime;
        if (elapsedMillis >= (long)TIME_TO_WIN_SECONDS * 1000) {
            gameWon = true;
            finalTime = elapsedMillis;
            saveHighScore();
            gameState = GameState.GAME_OVER;
        }

        for (Enemy enemy : enemies) {
            enemy.update(player);
        }

        Iterator<Bullet> bulletIterator = bullets.iterator();
        while (bulletIterator.hasNext()) {
            Bullet bullet = bulletIterator.next();
            bullet.update();
            if (bullet.isOffScreen(GAME_WIDTH, GAME_HEIGHT)) {
                bulletIterator.remove();
            }
        }

        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            Rectangle enemyRect = new Rectangle(enemy.x, enemy.y, enemy.size, enemy.size);
            bulletIterator = bullets.iterator();
            while (bulletIterator.hasNext()) {
                Bullet bullet = bulletIterator.next();
                Rectangle bulletRect = new Rectangle(bullet.x, bullet.y, bullet.size, bullet.size);
                if (enemyRect.intersects(bulletRect)) {
                    enemy.takeDamage(bullet.damage);
                    bulletIterator.remove();
                    if (!enemy.isAlive()) {
                        spawnRandomItem(enemy.x, enemy.y);
                        levelUp();
                        enemyIterator.remove();
                        break;
                    }
                }
            }
            if (!enemy.isAlive()) continue;

            Rectangle playerRect = new Rectangle(player.x, player.y, player.size, player.size);
            if (playerRect.intersects(enemyRect)) {
                player.takeDamage(enemy.contactDamage);
                enemyIterator.remove();
            }
        }

        if (player.hp <= 0) {
            gameWon = false;
            finalTime = elapsedMillis;
            saveHighScore();
            gameState = GameState.GAME_OVER;
        }

        boolean itemWasCollected = false;
        Iterator<Item> itemIterator = items.iterator();
        while (itemIterator.hasNext()) {
            Item item = itemIterator.next();
            int heal = item.checkCollision(player);
            if (heal > 0) {
                player.heal(heal);
                itemIterator.remove();
                itemWasCollected = true;
            }
        }
        if (itemWasCollected && items.isEmpty()) {
            Random rand = new Random();
            spawnRandomItem(rand.nextInt(GAME_WIDTH), rand.nextInt(GAME_HEIGHT));
        }

        enemySpawnCounter++;
        int spawnRate = Math.max(50, 150 - (currentLevel * 10));
        if (enemySpawnCounter >= spawnRate) {
            spawnRandomEnemy();
            enemySpawnCounter = 0;
        }
    }

    private String formatTime(long millis) {
        long totalSeconds = millis / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void shoot(int direction) {
        int bulletDx = 0, bulletDy = 0;
        if (direction == KeyEvent.VK_UP) bulletDy = -1;
        else if (direction == KeyEvent.VK_DOWN) bulletDy = 1;
        else if (direction == KeyEvent.VK_LEFT) bulletDx = -1;
        else if (direction == KeyEvent.VK_RIGHT) bulletDx = 1;
        if (bulletDx == 0 && bulletDy == 0) bulletDx = 1;
        bullets.add(new Bullet(player.x + player.size / 2 - 5, player.y + player.size / 2 - 5, bulletDx, bulletDy, bulletSpeedMultiplier));
    }

    private void spawnRandomItem(int x, int y) { items.add(new Item(x, y, 20)); }
    private void spawnRandomEnemy() {
        Random rand = new Random();
        int enemySize = 30;
        int x, y;
        do {
            x = rand.nextInt(GAME_WIDTH - enemySize);
            y = rand.nextInt(GAME_HEIGHT - enemySize);
        } while (Math.abs(x - player.x) < 200 && Math.abs(y - player.y) < 200);
        int speed = rand.nextInt(currentLevel) + 1;
        enemies.add(new Enemy(x, y, enemySize, speed));
    }
    private void levelUp() {
        currentLevel++;
        bulletSpeedMultiplier = BASE_BULLET_MULTIPLIER + (currentLevel - 1) * SPEED_INCREASE_PER_LEVEL;
    }

    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_LEFT) { moveX = -1; lastShootDirection = code; }
        else if (code == KeyEvent.VK_RIGHT) { moveX = 1; lastShootDirection = code; }
        else if (code == KeyEvent.VK_UP) { moveY = -1; lastShootDirection = code; }
        else if (code == KeyEvent.VK_DOWN) { moveY = 1; lastShootDirection = code; }
    }
    public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_LEFT && moveX == -1) { moveX = 0; }
        else if (code == KeyEvent.VK_RIGHT && moveX == 1) { moveX = 0; }
        if (code == KeyEvent.VK_UP && moveY == -1) { moveY = 0; }
        else if (code == KeyEvent.VK_DOWN && moveY == 1) { moveY = 0; }
    }
    public void keyTyped(KeyEvent e) {}

    @Override
    public void mousePressed(MouseEvent e) {
        int mx = e.getX();
        int my = e.getY();

        if (gameState == GameState.MENU) {
            if (playButton.contains(mx, my)) {
                resetGame();
            }
            if (highScoreButton.contains(mx, my)) {
                gameState = GameState.HIGH_SCORE;
            }
        } else if (gameState == GameState.GAME_OVER || gameState == GameState.HIGH_SCORE) {
            if (backButton.contains(mx, my)) {
                gameState = GameState.MENU;
            }
        }
    }

    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MiniGame());
    }
}