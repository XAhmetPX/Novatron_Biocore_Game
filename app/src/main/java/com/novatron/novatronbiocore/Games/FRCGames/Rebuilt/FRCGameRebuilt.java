package com.novatron.novatronbiocore.Games.FRCGames.Rebuilt;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;

import com.novatron.novatronbiocore.Configs;
import com.novatron.novatronbiocore.GamePanel;
import com.novatron.novatronbiocore.Games.FRCGames.AutoActions;
import com.novatron.novatronbiocore.Games.FRCGames.Rebuilt.Brains.NavGrid;
import com.novatron.novatronbiocore.Games.FRCGames.Rebuilt.Brains.RobotBrain;
import com.novatron.novatronbiocore.Games.Game;
import com.novatron.novatronbiocore.R;
import com.novatron.novatronbiocore.tools.CanvasButton;
import com.novatron.novatronbiocore.tools.DegreeStickN;
import com.novatron.novatronbiocore.tools.FloatingDegreeStickN;
import com.novatron.novatronbiocore.tools.FloatingJoystick;
import com.novatron.novatronbiocore.tools.ImageStore;
import com.novatron.novatronbiocore.tools.Joystick;
import com.novatron.novatronbiocore.tools.Viewport;
import com.novatron.novatronbiocore.Games.FRCGames.Physic3D;

import java.util.ArrayList;
import java.util.Locale;

public class FRCGameRebuilt implements Game{

    private static final float BALL_SPACING = FuelBall.RADIUS * 2 + 0.02f;

    //EKSEN İSİMLENDİRMESİ (FRC kılavuzuyla uyumlu, tüm FRC dosyalarında geçerli):
    //  x = WIDTH  = sahanın KISA kenarı (~8 m)
    //  y = HEIGHT = yükseklik (3. boyut)
    //  z = DEPTH  = sahanın UZUN kenarı (~16 m)
    //Fizik dünyasında konum/hız Vector3'tür ve sıra her yerde (x, y, z)'dir. Yer düzleminde çalışan API'ler isimde XZ taşır.
    //Açı: 0 = +x yönü, +x'ten +z'ye doğru artar.
    //2D ekranda saha yatay görünür: z ekranda SAĞA, x ekranda YUKARI doğru artar.

    //engel uzunlukları (W = x yönündeki ölçü, D = z yönündeki ölçü, H = yükseklik)
    public static final float TRENCH_STICK_D = 0.088f;
    public static final float TRENCH_STICK_W = 1.279f;
    public static final float TRENCH_STICK_H = 0.5652f;
    public static final float TRENCH_BODY_W = 0.298f;
    public static final float TRENCH_BODY_D = 1.193f;
    public static final float TRENCH_BODY_H = 0.593f;


    public static final float BUMP_W = 1.854f;
    public static final float BUMP_D = 1.128f;
    public static final float BUMP_H = 0.1654f;

    public static final float HUB_W = 1.19f;
    public static final float HUB_D = HUB_W;
    public static final float HUB_H = 1.83f;

    public static final float TOWER_Z_OFFSET = 1.143f; //z yönünde (uzun kenar boyunca)
    public static final float TOWER_W = 0.895f;
    public static final float TOWER_D = 0.076f;
    public static final float TOWER_H = 1.822f;

    public static final float DEPOT_FRAME_W = 0.0762f;
    public static final float DEPOT_OFFSET_X = 1.57f; //x yönünde (yan duvardan)
    public static final float DEPOT_W = (BALL_SPACING * 6) + DEPOT_FRAME_W * 2; //x yönü: 6 sütun top
    public static final float DEPOT_D = (BALL_SPACING * 4) + DEPOT_FRAME_W * 2; //z yönü: 4 sıra top

    //alan uzunlukları
    public static final float ALLIANCE_ZONE_DEPTH = 4.03f; //z yönü
    public static final float NEUTRAL_ZONE_DEPTH = 8.38f;  //z yönü
    public static final float FIELD_DEPTH_METERS = ALLIANCE_ZONE_DEPTH * 2 + NEUTRAL_ZONE_DEPTH; //z ekseni (uzun kenar)
    public static final float FIELD_WIDTH_METERS = (TRENCH_STICK_W + TRENCH_BODY_W + BUMP_W) * 2 + HUB_W;              //x ekseni (kısa kenar)

    //süreler
    private static final int TELEOP_TIME = 140 * 60;
    private static final int AUTONOMOUS_TIME = 20 * 60;
    private static final int AUTONOMOUS_AND_TELEOP_END_WAIT_TIME = (int)(3.5 * 60);

    //outpost: toplar robotun ÜSTÜNE dökülür, üst üste binmesinler diye farklı yüksekliklerde doğar
    private static final float OUTPOST_DROP_HEIGHT  = 1.0f;                       //ilk topun tabanı (m)
    private static final float OUTPOST_DROP_SPACING = FuelBall.RADIUS * 2f + 0.05f; //toplar arası dikey boşluk
    private static final float OUTPOST_DROP_JITTER  = 0.1f;                       //robot merkezinden ± yatay dağılım (m)

    /** Tek tek her id için preload/remove yazmamak için kullanılan tüm resim ID'lerinin
     * bulunduğu dizi. For döngüsü ile koyalca taranabilir.*/
    private final int[] IDS = {
            R.drawable.frc_game_counter, R.drawable.frc_game_counter_autonomous,
            R.drawable.frc_rebuilt_field, R.drawable.frc_rebuilt_hub_active_arrow,
            R.drawable.frc_rebuilt_trench_stick_blue, R.drawable.frc_rebuilt_trench_stick_red,
            R.drawable.frc_rebuilt_tower_blue, R.drawable.frc_rebuilt_tower_red,
            R.drawable.frc_rebuilt_net, R.drawable.frc_rebuilt_fuelball,

            //ROBOTLAR
            R.drawable.frc_rebuilt_robot_10202_bottom, R.drawable.frc_rebuilt_robot_10202_top,
            R.drawable.frc_rebuilt_robot_10202_shooter,

            //TODO temp
            R.drawable.frc_rebuilt_robot_blue_temp, R.drawable.frc_rebuilt_robot_red_temp
    };

    final GamePanel gp;
    private Joystick joystick;
    private DegreeStickN degreeStick;
    private CanvasButton btnIntake, btnShot;
    final Viewport viewport;
    private State state = State.RUNNING;
    private boolean isPreloaded = false;

    //-----objects-----
    private Physic3D physic;
    RobotRebuilt playerRobot;
    private static final float DT = 1.0f / 60.0f;
    //intake güncellemesi için (tüm cisimleri taramamak için)
    private final java.util.List<RobotRebuilt> robots = new ArrayList<>();
    private FuelBall[] allRedOutpost, allBlueOutpost;
    //atış planlaması için (RobotRebuilt.canShootFrom): topu durduran sabit engeller (sensör olmayanlar), preloadGame'de bir kez toplanır
    private Physic3D.Obstacle[] solidObstacles = new Physic3D.Obstacle[0];
    //botların yol bulması için saha haritaları: robot yüksekliği başına bir tane (hendek çubuğunun altından geçebilme yüksekliğe bağlı)
    private final java.util.HashMap<Float, NavGrid> navGrids = new java.util.HashMap<>();

    private int redOutpostCount, blueOutpostCount;
    private float redOutpostCounter, blueOutpostCounter;

    //buton (UI thread) yazar, oyun thread'i okur: volatile değerin görünürlüğünü garanti eder
    private volatile boolean intakeOn;
    private volatile boolean shootOn;

    //gösterge
    private int redAllianceScore, blueAllianceScore;
    private int time;
    private boolean inAutonomous;
    private float timeWidth;
    private float teleopWidth, teleopTimeWidth;

    //paints
    private Paint indicatorScorePaint;
    private Paint indicatorTimePaint;
    private Paint indicatorTeleopPaint;
    private Paint indicatorTeleopTimePaint;

    private float playerPointerTextX;

    private float touchX, touchZ;

    public FRCGameRebuilt(GamePanel gp){
        this.gp = gp;
        //noinspection SuspiciousNameCombination
        this.viewport = new Viewport(FIELD_DEPTH_METERS, FIELD_WIDTH_METERS); //(ekran yatayı = z, ekran dikeyi = x)

        updateScreenSize();
    }

    @Override
    public void updateScreenSize(){
        viewport.updateScreenSize(gp.SCREEN_WIDTH, gp.SCREEN_HEIGHT);

        final float uiTile = gp.tileSize * Configs.UI_SCALE;

        if(degreeStick != null){
            degreeStick.setOuterRadius(uiTile * 1.7f);
            if(degreeStick instanceof FloatingDegreeStickN){
                FloatingDegreeStickN ds = (FloatingDegreeStickN) degreeStick;
                ds.setArea(gp.SCREEN_WIDTH / 2.0f, 0, gp.SCREEN_WIDTH, gp.SCREEN_HEIGHT);
            }
        }

        if(joystick != null){
            joystick.setOuterRadius(uiTile * 1.7f);
            if(joystick instanceof FloatingJoystick){
                FloatingJoystick js = (FloatingJoystick) joystick;
                js.setArea(0, 0, gp.SCREEN_WIDTH / 2.0f, gp.SCREEN_HEIGHT);
            }
        }

        float padding = uiTile * 0.1f;

        if(btnShot != null && degreeStick != null){
            float right = gp.SCREEN_WIDTH - padding;
            float left = right - uiTile * 2;
            float bottom = gp.SCREEN_HEIGHT - (50 + degreeStick.getRadius()*2 + padding);
            float top = bottom - uiTile * 2;
            btnShot.setBounds(left, top, right, bottom);
        }

        if(btnIntake != null && joystick != null){
            float right = padding + uiTile * 2;
            float bottom = gp.SCREEN_HEIGHT - (50 + joystick.getOuterRadius()*2 + padding);
            float top = bottom - uiTile * 2;
            btnIntake.setBounds(padding, top, right, bottom);
        }
    }

    @Override
    public void update(){
        if(joystick == null || degreeStick == null || btnIntake == null || btnShot == null) return;
        if(physic == null) return;

        if(!inAutonomous && playerRobot != null && time > 0){
            //ekranda yukarı = +x, sağa = +z
            float inputX = (float)-joystick.getValueY();
            float inputZ = (float)joystick.getValueX();
            //degreeStick ekran açısı verir (0 = sağ, saat yönünün tersi pozitif); heading'e (0 = +x) çevir
            float targetHeading = (float)(Math.PI / 2.0 - degreeStick.getRadian());

            playerRobot.setInputs(inputX, inputZ, targetHeading);
            playerRobot.intakeActive = intakeOn;

            if(shootOn){
                if(playerRobot.shouldTurnTarget())
                    playerRobot.setTargetHeading(playerRobot.getShotHeading());
                playerRobot.shoot();
            }
        }

        for(int i = 0; i < physic.entities.size(); i++)
            physic.entities.get(i).update(DT);

        redOutpostCounter = Math.max(0, redOutpostCounter - DT);
        blueOutpostCounter = Math.max(0, blueOutpostCounter - DT);
        //top dökülmesi için robotun köşelere göre maks uzaklığı
        float distance = (RobotRebuilt.ROBOT_SIZE/2f + 0.50f);
        //outpostlar altlarında takım robotu varsa top döker
        for(RobotRebuilt robot : robots){
            if(robot.getIntakeCapacity() == robot.getIntakeCount()) continue; //deposu dolu

            //mavi outpost için kontrol
            if(robot.isBlueAlliance){
                if(blueOutpostCounter > 0) continue; //tüm topları birden bırakmasın diye biraz bekle
                if(!(robot.position.z >= FIELD_DEPTH_METERS - distance &&
                        robot.position.x >= FIELD_WIDTH_METERS - distance))
                    continue; //depoya yeterince yakın değilse atla

                //en az 1 top düşmeli
                dropOutpostBalls(robot, true, physic.random.nextInt(4) + 1);
                blueOutpostCounter = 0.2f;
            }
            //kırmızı outpost için kontrol
            else{
                if(redOutpostCounter > 0) continue;
                if(!(robot.position.z <= distance && robot.position.x <= distance)) continue;

                dropOutpostBalls(robot, false, physic.random.nextInt(4) + 1);
                redOutpostCounter = 0.2f;
            }
        }

        physic.solveCollisions();

        //çarpışmalar kesinleştikten sonra intake'ler topları alır
        for(int i = 0; i < robots.size(); i++)
            robots.get(i).updateIntake();

        playSoundEffect();
        time--;
        //otonom ve teleop bitişinde robot girdilerini sıfırla
        if((inAutonomous && time == 59) || (!inAutonomous && time == 0)){
            for(RobotRebuilt robot : robots)
                robot.stopAutonomous();
        }
        if(time <= 0){
            if(inAutonomous){
                if(time <= -AUTONOMOUS_AND_TELEOP_END_WAIT_TIME){
                    //otonomdan teleopa geç
                    time = TELEOP_TIME;
                    inAutonomous = false;
                }
                else if(time == -(AUTONOMOUS_AND_TELEOP_END_WAIT_TIME - 60)){
                    gp.vibration.vibrateOneShot(500, 210);
                }
            }
            else{
                if(time <= - AUTONOMOUS_AND_TELEOP_END_WAIT_TIME){
                    //oyun bitti
                    state = State.GAME_OVER;
                }
            }
        }
    }
    /** Outpost'un altındaki robotun üstüne 'count' top döker (havuz boşalırsa durur). */
    private void dropOutpostBalls(RobotRebuilt robot, boolean blue, int count){
        final FuelBall[] pool = (blue) ? allBlueOutpost : allRedOutpost;
        for(int i = 0; i < count; i++){
            if((blue) ? isBlueOutpostEmpty() : isRedOutpostEmpty()) return; //yakıt kalmamış
            FuelBall ball = pool[(blue) ? --blueOutpostCount : --redOutpostCount];

            float x = robot.position.x + (physic.random.nextFloat() * 2f - 1f) * OUTPOST_DROP_JITTER;
            float z = robot.position.z + (physic.random.nextFloat() * 2f - 1f) * OUTPOST_DROP_JITTER;
            float y = OUTPOST_DROP_HEIGHT + i * OUTPOST_DROP_SPACING;
            ball.respawn(x, y, z, 0f, 0f, 0f);
            physic.addEntity(ball);
        }
    }
    /** Mevcut zamana göre ses efekti oynatır */
    private void playSoundEffect(){
        if(inAutonomous){
            switch(time){
                case 20 * 60: gp.audioSystem.playSound(R.raw.frc_game_match_start); break;
                case 0: gp.audioSystem.playSound(R.raw.frc_game_end); break;
            }
        }
        else{
            switch(time){
                case TELEOP_TIME: gp.audioSystem.playSound(R.raw.frc_game_teleop_start); break;

                case 130 * 60:
                case (int)(106.5 * 60):
                case (int)(81.5 * 60):
                case 56 * 60:
                    gp.audioSystem.playSound(R.raw.frc_game_hub_change); break;

                case 31 * 60: gp.audioSystem.playSound(R.raw.frc_game_end_game); break;
                case 60: gp.audioSystem.playSound(R.raw.frc_game_end); break;
            }
        }
    }

    @Override
    public void draw(Canvas canvas){
        if(canvas == null) return;

        canvas.drawColor(Color.parseColor("#313131"));

        //-----------------------------SAHA ÇİZİMİ-----------------------------
        gp.imageStore.drawScaledPixelImageWithCenter(canvas, R.drawable.frc_rebuilt_field, gp.SCREEN_WIDTH/2f, gp.SCREEN_HEIGHT/2f,
                viewport.toPixelSize(FIELD_DEPTH_METERS), viewport.toPixelSize(FIELD_WIDTH_METERS));

        //----------------------------CANLİ ÇİZİMİ----------------------------
        physic.drawEntities(canvas, gp.imageStore); //tabanı yüksek olan cisim üstte çizilir

        //eğer sayaç sırasında isek hangi robotun oyuncu olduğunu göster
        if(gp.gameState == GamePanel.GameState.START_COUNTER && playerRobot != null){
            float drawX = viewport.toPixelX(playerRobot.position.z) - playerPointerTextX/2f;
            float drawY = viewport.toPixelY(playerRobot.position.x + Physic3D.Robot.ROBOT_SIZE/2f);
            canvas.drawText(gp.getContext().getString(R.string.you), drawX, drawY, gp.ui.fontScore);
        }

        //-------------------------------GÖSTERGE------------------------------
        final float indicatorH = gp.tileSize * 1.1f;
        drawIndicator(canvas, gp.SCREEN_WIDTH/2f, 20 + indicatorH/2f, indicatorH * 8f, indicatorH);

        if(!inAutonomous){
            //----------UI----------
            if(degreeStick != null) degreeStick.draw(canvas);
            if(joystick != null) joystick.draw(canvas);
            if(!Configs.IS_USE_FLOATING_VIEWS){
                if(btnIntake != null) btnIntake.draw(canvas);
                if(btnShot != null) btnShot.draw(canvas);
            }
        }

        //--------DEBUG--------
        if(!Configs.DEBUG) return;
        String text = String.format(Locale.US, "X: %f, Z: %f", touchX, touchZ);
        canvas.drawText(text, 20, gp.SCREEN_HEIGHT - 40, gp.ui.fontDebugText);
    }
    private void drawIndicator(Canvas canvas, float centerX, float centerY, float width, float height){
        gp.imageStore.drawScaledPixelImageWithAlphaAndCenter(canvas,(inAutonomous)
                ? R.drawable.frc_game_counter_autonomous : R.drawable.frc_game_counter, centerX, centerY, width, height, 168);
        double px = width / 256.0;
        float textX;
        float textY;
        String text;

        //ortadaki sayaç
        textX = centerX - timeWidth/2f;
        textY = centerY + (float)(px * 5);
        int tempTime = Math.max((inAutonomous) ? ((time < 60) ? TELEOP_TIME : time) : time, 0) / 60;
        text = String.format(Locale.US, "%01d:%02d", tempTime/60, tempTime % 60);
        canvas.drawText(text, textX, textY, indicatorTimePaint);

        //kırmızı skor
        text = String.valueOf(redAllianceScore);
        textY = centerY + (float)(px * 5);
        textX = centerX - (float)(px * 29.5f)
                - indicatorScorePaint.measureText(text)/2;
        canvas.drawText(text, textX, textY, indicatorScorePaint);

        //mavi skor
        text = String.valueOf(blueAllianceScore);
        textX = centerX + (float)(px * 29.5f)
                - indicatorScorePaint.measureText(text)/2f;
        canvas.drawText(text, textX, textY, indicatorScorePaint);

        if(isBlueHubActive())
            gp.imageStore.drawScaledPixelImageWithCenter(canvas, R.drawable.frc_rebuilt_hub_active_arrow,
                    centerX + width / 2f + gp.tileSize, centerY,
                    gp.tileSize/2f, gp.tileSize/2f);

        if(isRedHubActive())
            gp.imageStore.drawScaledPixelImageWithCenterAndRotate(canvas, R.drawable.frc_rebuilt_hub_active_arrow,
                    centerX - (width / 2f + gp.tileSize), centerY,
                    gp.tileSize/2f, gp.tileSize/2f, 180f);

        if(inAutonomous) return;

        //teleop periyotu
        text = String.format(Locale.US, "%01d/%01d",getCurrentPeriod(), 6);
        textY = centerY + (float)(px * 14.5);
        textX = centerX - (float)(px * 3.65) - teleopWidth/2f;
        canvas.drawText(text, textX, textY, indicatorTeleopPaint);

        //teleop periyotu kalan süre
        text = String.format(Locale.US, "%02d", getRemainingTimeInPeriod());
        textX = centerX + (float)(px * 10.5) - teleopTimeWidth/2f;
        canvas.drawText(text, textX, textY, indicatorTeleopTimePaint);
    }

    @Override
    public boolean handleTouch(MotionEvent event){
        if(Configs.DEBUG){
            touchX = viewport.toMeterY(event.getY()); //ekran dikeyi = x
            touchZ = viewport.toMeterX(event.getX()); //ekran yatayı = z
        }
        if(inAutonomous) return false;
        //UI thread'i, oyun thread'i destroyGame() ile nesneleri null yaparken çağrılabilir: yerel kopyayla koru
        final Joystick joystick = this.joystick;
        final CanvasButton btnIntake = this.btnIntake;
        final CanvasButton btnShoot = this.btnShot;
        final DegreeStickN degreeStick = this.degreeStick;
        if(joystick == null || btnIntake == null || degreeStick == null || btnShoot == null) return false;

        return (btnShoot.handleTouch(event) || joystick.handleTouch(event)) | (btnIntake.handleTouch(event) || degreeStick.handleTouch(event));
    }

    @Override
    public void preloadGame(){
        if(isPreloaded) return;
        physic = new Physic3D(FIELD_WIDTH_METERS, FIELD_DEPTH_METERS); //(x ölçüsü, z ölçüsü)

        final float RED_ALLIANCE_Z = ALLIANCE_ZONE_DEPTH - RobotRebuilt.ROBOT_SIZE / 2f;
        final float BLUE_ALLIANCE_Z = FIELD_DEPTH_METERS - RED_ALLIANCE_Z;

        //-----------------------------------KIRMIZI İTTİFAK-----------------------------------
        /**/
        addRobot(new RobotRebuilt(7.4f, 0f, RED_ALLIANCE_Z, (float) Math.toRadians(180), 0.4f, 30,  false,
                0.3f, 58f, 0.41f).setCanThrowToAllianceArea(true).setAutoScript(AutoActionSetter::setRobot1Autonomous));
        /**/
        addRobot(new RobotRebuilt(4.1f, 0f, RED_ALLIANCE_Z, (float) Math.toRadians(180), 0.64f, 35,  false,
                0.2f, 60f, 0.69f).setAutoScript(AutoActionSetter::setRobot2Autonomous).setMaxShooterRotateAngle((float)Math.toRadians(5)));
        /* 10202'nin (bizim takımın) robotu */
        this.playerRobot = addRobot(new RobotRebuilt(2.7f, 0f, RED_ALLIANCE_Z, (float) Math.toRadians(0), 0.62f, 10, false,
                1.0f, 65f, 0.64f){
            private float shooterAngle = heading;

            @Override
            public void draw(Canvas canvas, ImageStore imageStore){
                super.draw(canvas, imageStore);

                imageStore.drawScaledPixelImageWithCenterAndRotate(canvas, R.drawable.frc_rebuilt_robot_10202_shooter,
                        viewport.toPixelX(getShooterWorldZ()), viewport.toPixelY(getShooterWorldX()),
                        viewport.toPixelSize(0.24f), viewport.toPixelSize(0.24f), (float)Math.toDegrees(super.heading + shooterAngle));
            }

            @Override
            public boolean shoot(){
                boolean isSuccess = super.shoot();
                if(isSuccess)
                    shooterAngle = this.heading - getShotHeading();
                return isSuccess;
            }
        }
                .setAutoScript(AutoActionSetter::setRobot3Autonomous)
                .setShooterPositionFromCenter(-0.2f, 0.2f)
                .setCanThrowToAllianceArea(true)
                .setMaxShooterRotateAngle((float)Math.toRadians(90))
                .setTextureIDs(R.drawable.frc_rebuilt_robot_10202_bottom, R.drawable.frc_rebuilt_robot_10202_top));

        //-------------------------------------MAVİ İTTİFAK-------------------------------------
        /**/
        addRobot(new RobotRebuilt(7.4f, 0f, BLUE_ALLIANCE_Z, (float) Math.toRadians(180), 0.55f, 35,  true,
                0.15f, 62f, 0.57f).setAutoScript(AutoActionSetter::setRobot4Autonomous)
                .setCanShootMultiBall(true)
                .setMaxShooterRotateAngle((float)Math.toRadians(5)));
        /**/
        addRobot(new RobotRebuilt(5.8f, 0f, BLUE_ALLIANCE_Z, (float) Math.toRadians(270), 0.4f, 25,  true,
                0.25f, 60f, 0.41f).setAutoScript(AutoActionSetter::setRobot5Autonomous)
                .setMaxShooterRotateAngle((float)Math.toRadians(5)));
        /**/
        addRobot(new RobotRebuilt(0.7f, 0f, BLUE_ALLIANCE_Z, (float) Math.toRadians(0), 0.54f, 40,  true,
                0.09f, 60f, 0.59f).setAutoScript(AutoActionSetter::setRobot6Autonomous));

        //-------------------------------------YAKIT TOPLAR------------------------------------

        //(cols = x yönündeki sütun sayısı, rows = z yönündeki sıra sayısı)
        //merkez
        spawnBallGridCentered(FIELD_WIDTH_METERS / 2f, FIELD_DEPTH_METERS / 2f, 30, 12);

        int depotCols = 6, depotRows = 4;
        float depotCenterX = DEPOT_OFFSET_X + DEPOT_W / 2f;

        //kırmızı depo
        spawnBallGridCentered(FIELD_WIDTH_METERS - depotCenterX, DEPOT_D / 2f, depotCols, depotRows);

        //mavi depo
        spawnBallGridCentered(depotCenterX, FIELD_DEPTH_METERS - DEPOT_D / 2f, depotCols, depotRows);

        allRedOutpost = new FuelBall[24];
        allBlueOutpost = new FuelBall[allRedOutpost.length];
        for(int i = 0; i < allRedOutpost.length; i++){
            allRedOutpost[i] = new FuelBall(0, 0, 0);
            allBlueOutpost[i] = new FuelBall(0, 0, 0);
        }

        //---------------------------------------ENGELLER---------------------------------------
        setObstacles();
        collectSolidObstacles();
        for(RobotRebuilt robot : robots) getNavGrid(robot); //haritaları maç içinde kurup kare atlatmamak için şimdi kur

        //-------------------------------JOYSTICK VE DEGREE_STICK-------------------------------
        if(Configs.IS_USE_FLOATING_VIEWS){
            degreeStick = new FloatingDegreeStickN();
            joystick = new FloatingJoystick();
        }
        else{
            degreeStick = new DegreeStickN(gp.SCREEN_WIDTH, gp.SCREEN_HEIGHT);
            degreeStick.setPosition(DegreeStickN.Position.BOTTOM_RIGHT);

            joystick = new Joystick(gp.SCREEN_WIDTH, gp.SCREEN_HEIGHT);
            joystick.setPosition(Joystick.Position.BOTTOM_LEFT);
        }
        btnIntake = new CanvasButton(0, 0, 0, 0,
                gp.getContext().getString(R.string.intake)+"OFF", Color.parseColor("#66000000"));
        btnIntake.setOnClickListener(() -> {
            //noinspection NonAtomicOperationOnVolatileField
            intakeOn = !intakeOn;
            updateIntakeLabel();
        });
        btnShot = new CanvasButton(0, 0, 0, 0,
                gp.getContext().getString(R.string.shoot), Color.parseColor("#66000000"));
        btnShot.setOnDownListener(() -> shootOn = true);
        btnShot.setOnClickListener(() -> shootOn = false);

        //-------------------------------------GÖSTERGE-------------------------------------
        indicatorScorePaint = new Paint();
        indicatorScorePaint.setColor(Color.WHITE);
        indicatorScorePaint.setTypeface(gp.ui.pixelFont);
        indicatorScorePaint.setTextSize(gp.tileSize*0.25f);

        indicatorTimePaint = new Paint(indicatorScorePaint);
        indicatorTimePaint.setColor(Color.BLACK);
        indicatorTimePaint.setTextSize(gp.tileSize*0.22f);
        timeWidth = indicatorTimePaint.measureText("0:00");

        indicatorTeleopPaint = new Paint(indicatorTimePaint);
        indicatorTeleopPaint.setTextSize(gp.tileSize*0.16f);
        teleopWidth = indicatorTeleopPaint.measureText("0/6");

        indicatorTeleopTimePaint = new Paint(indicatorTeleopPaint);
        indicatorTeleopTimePaint.setTextSize(gp.tileSize*0.13f);
        teleopTimeWidth = indicatorTeleopTimePaint.measureText("00");

        playerPointerTextX = gp.ui.fontScore.measureText(gp.getContext().getString(R.string.you));


        for(int id : IDS) gp.imageStore.preloadImage(id);

        gp.audioSystem.loadSound(R.raw.frc_game_end);
        gp.audioSystem.loadSound(R.raw.frc_game_end_game);
        gp.audioSystem.loadSound(R.raw.frc_game_hub_change);
        gp.audioSystem.loadSound(R.raw.frc_game_match_start);
        gp.audioSystem.loadSound(R.raw.frc_game_teleop_start);

        isPreloaded = true;
    }
    private void setObstacles(){

        final float RED_OBSTACLES_CENTER_Z = getHubCenterZ(false);
        //-------------------KIRMIZI-------------------
        //merkez
        addHub(RED_OBSTACLES_CENTER_Z, false);
        //hendek 1
        addTrench(RED_OBSTACLES_CENTER_Z, false);
        //hendek 2
        addTrench(RED_OBSTACLES_CENTER_Z, true);
        //tümsek 1
        addBump(RED_OBSTACLES_CENTER_Z, false);
        //tümsek 2
        addBump(RED_OBSTACLES_CENTER_Z, true);
        //kule
        addTower(true);
        //kule filesi
        addNet(RED_OBSTACLES_CENTER_Z + 0.8919f);


        final float BLUE_OBSTACLES_CENTER_Z = getHubCenterZ(true);
        //---------------------MAVİ--------------------
        //merkez
        addHub(BLUE_OBSTACLES_CENTER_Z, true);
        //hendek 1
        addTrench(BLUE_OBSTACLES_CENTER_Z, false);
        //hendek 2
        addTrench(BLUE_OBSTACLES_CENTER_Z, true);
        //tümsek 1
        addBump(BLUE_OBSTACLES_CENTER_Z, false);
        //tümsek 2
        addBump(BLUE_OBSTACLES_CENTER_Z, true);
        //kule
        addTower(false);
        //kule filesi
        addNet(BLUE_OBSTACLES_CENTER_Z - 0.8919f);
    }
    /** Atış yolunu kesebilecek sabit engelleri (sensör olmayan Obstacle'lar: hub, hendek, kule, file) toplar. */
    private void collectSolidObstacles(){
        ArrayList<Physic3D.Obstacle> list = new ArrayList<>();
        for(Physic3D.PhysicsEntity e : physic.entities)
            if(e instanceof Physic3D.Obstacle && !e.isSensor) list.add((Physic3D.Obstacle) e);
        solidObstacles = list.toArray(new Physic3D.Obstacle[0]);
    }
    private void addHub(float startZ, boolean isBlueHub){
        physic.addEntity(new Physic3D.Obstacle(
                getHubCenterX(), 0, startZ, 0,
                HUB_W, HUB_H, HUB_D, viewport){

            private static final float HUB_EXIT_HEIGHT     = 0.35f; //çıkış yüksekliği (topun tabanı, m)
            private static final float HUB_EXIT_MIN_SPEED  = 1.0f;  //ortaya doğru çıkış hızı aralığı (m/s)
            private static final float HUB_EXIT_MAX_SPEED  = 3.0f;
            private static final float HUB_EXIT_SIDE_SPEED = 0.8f;  //yanlara rastgele dağılım (±m/s)

            private final int signum = (isBlueHub) ? -1 : 1;
            //bu karelerde tepesine inen toplar (update işler)
            private final ArrayList<FuelBall> scored = new ArrayList<>();

            @Override
            protected void onEntityLanded(Physic3D.PhysicsEntity landed){
                if(getWorld() == null) return;
                if(!(landed instanceof FuelBall)) return;
                FuelBall ball = (FuelBall)landed;

                //bu, topun update'i içinden (updateVertical) çağrılır ve sonrasında topun y/supportedBy'ını kendisi yazar,
                //o yüzden topu burada taşımak yerine sıraya alırız. Sekme yüzünden aynı top birden çok kez gelebilir: bir kez say.
                for(int i = 0; i < scored.size(); i++) if(scored.get(i) == ball) return;
                scored.add(ball);
            }

            @Override
            public void update(float dt){
                if(scored.isEmpty()) return;

                for(int i = 0; i < scored.size(); i++){
                    FuelBall b = scored.get(i);
                    if(world == null || b.getWorld() != world) continue;

                    if(time > 59){ //süre bittmediyse
                        if(isBlueHub && isBlueHubActive()) blueAllianceScore++;
                        if(!isBlueHub && isRedHubActive()) redAllianceScore++;
                    }

                    java.util.Random r = world.random;

                    float halfSpan = HUB_W / 2f - FuelBall.RADIUS - 0.05f;
                    float x = position.x + (r.nextFloat() * 2f - 1f) * halfSpan;
                    float z = position.z + signum * (HUB_D / 2f + FuelBall.RADIUS + 0.03f);
                    float vz = signum * (HUB_EXIT_MIN_SPEED + r.nextFloat() * (HUB_EXIT_MAX_SPEED - HUB_EXIT_MIN_SPEED));
                    float vx = (r.nextFloat() * 2f - 1f) * HUB_EXIT_SIDE_SPEED;

                    b.respawn(x, HUB_EXIT_HEIGHT, z, vx, 0f, vz);
                }
                scored.clear();
            }

            @Override
            public void resetState(){
                super.resetState();
                scored.clear();
            }
        });
    }
    private void addTrench(float startZ, boolean subtractWidth){
        boolean isBlue = (startZ > FIELD_DEPTH_METERS/2f);
        //çubuk
        float startX = (subtractWidth) ? FIELD_WIDTH_METERS - TRENCH_STICK_W / 2f : (TRENCH_STICK_W / 2f);
        physic.addEntity(new Physic3D.Obstacle(
                startX, TRENCH_STICK_H, ((isBlue) ? 0 : 0.02f) + startZ, 0,
                TRENCH_STICK_W, TRENCH_STICK_D, TRENCH_STICK_D, viewport){

            private final int id = (isBlue) ? R.drawable.frc_rebuilt_trench_stick_blue : R.drawable.frc_rebuilt_trench_stick_red;

            @Override
            public void draw(Canvas canvas, ImageStore imageStore){
                //noinspection SuspiciousNameCombination
                imageStore.drawScaledPixelImageWithCenter(canvas, id,
                        viewport.toPixelX(startZ), viewport.toPixelY(startX),
                        viewport.toPixelSize(TRENCH_STICK_D), viewport.toPixelSize(TRENCH_STICK_W));
            }
        });
        //gövde
        startX = (subtractWidth) ? FIELD_WIDTH_METERS - (TRENCH_STICK_W + TRENCH_BODY_W/2f) : TRENCH_STICK_W + TRENCH_BODY_W/2f;
        physic.addEntity(new Physic3D.Obstacle(
                startX, 0, startZ, 0,
                TRENCH_BODY_W, TRENCH_BODY_H, TRENCH_BODY_D, viewport));
    }
    private void addBump(float startZ, boolean subtractFieldWidth){
        float startX = (subtractFieldWidth) ? FIELD_WIDTH_METERS - (TRENCH_STICK_W + TRENCH_BODY_W + BUMP_W/2f)
                : TRENCH_STICK_W + TRENCH_BODY_W + BUMP_W/2f;

        physic.addEntity(new Physic3D.Obstacle(startX, -BUMP_H/2f, startZ, 0,
                BUMP_W, BUMP_H, BUMP_D, viewport){

            private static final float ANGLE_DEGREES = 20f;       //rampa eğimi
            private static final float BALL_ROLL_FACTOR = 5f / 7f; //yuvarlanan dolu küre
            private static final float BALL_SLOPE_FRICTION = 0.3f; //rampada top sürtünmesi (m/s²)
            //g * sin * cos
            private final float slopeAccel = Physic3D.GRAVITY * 0.5f * (float)Math.sin(Math.toRadians(2f * ANGLE_DEGREES));

            {
                entityStayListener = (e) -> {
                    if(e instanceof Physic3D.Ball) applyToBall((Physic3D.Ball)e);
                };
            }

            private void applyToBall(Physic3D.Ball ball){
                if(ball.position.y > 0f || ball.velocity.y > 0f) return; //havadaki topa eğim etkimez
                final float a = slopeAccel * BALL_ROLL_FACTOR * share(ball, ball.getRadius());
                if(a == 0f) return;

                ball.velocity.z += a * DT;
                //Ball.update zemin sürtünmesini uygulayacak: rampada fazla gelen kısmı önden geri ver
                final float speed = (float)Math.hypot(ball.velocity.x, ball.velocity.z);
                if(speed <= 0f) return;
                final float extra = Math.max(0f, ball.getGroundFriction() - BALL_SLOPE_FRICTION) * DT;
                final float scale = (speed + extra) / speed;
                ball.velocity.x *= scale;
                ball.velocity.z *= scale;
            }

            /** -1..1: cismin bastığı alanın iki rampaya dağılımı (+ ise yokuş aşağı +z yönü) */
            private float share(Physic3D.PhysicsEntity e, float half){
                final float x = e.position.x, z = e.position.z;
                final float onWidth = overlap(x - half, x + half, position.x - width / 2f, position.x + width / 2f);
                final float onLowZ  = overlap(z - half, z + half, position.z - depth / 2f, position.z);
                final float onHighZ = overlap(z - half, z + half, position.z, position.z + depth / 2f);
                return (onWidth / (2f * half)) * ((onHighZ - onLowZ) / (2f * half));
            }

            private float overlap(float aMin, float aMax, float bMin, float bMax){
                return Math.max(0f, Math.min(aMax, bMax) - Math.max(aMin, bMin));
            }

        }.setSensor(true));
    }
    private void addTower(boolean isRedAlliance){
        float startZ = (isRedAlliance) ? TOWER_Z_OFFSET : FIELD_DEPTH_METERS - TOWER_Z_OFFSET;
        physic.addEntity(new Physic3D.Obstacle(
                FIELD_WIDTH_METERS/2f, 0, startZ, 0,
                TOWER_W, TOWER_H, TOWER_D, viewport){

            private final boolean isBlue = (startZ > FIELD_DEPTH_METERS/2f);

            @Override
            public void draw(Canvas canvas, ImageStore imageStore){
                imageStore.drawScaledPixelImageWithCenter(canvas,
                        (isBlue) ? R.drawable.frc_rebuilt_tower_blue : R.drawable.frc_rebuilt_tower_red,
                        viewport.toPixelX(startZ + ((isBlue) ? 1f : -1f) * TOWER_Z_OFFSET/2f), viewport.toPixelY(startX + 0),
                        viewport.toPixelSize(1.20f), viewport.toPixelSize(0.94f));
            }
        });
    }
    private void addNet(float startZ){
        physic.addEntity(new Physic3D.Obstacle(
                FIELD_WIDTH_METERS/2f, HUB_H, startZ, 0,
                1.4419f, 1.6299f, 0.05f, viewport){

            private final boolean isBlue = (startZ > FIELD_DEPTH_METERS/2f);
            private final float drawMX = this.startZ + ((isBlue) ? 1f : -1f) * 0.40f;
            {
                //canlının yataydaki hızını sonlandır
                entityIntersectListener = (other, impactSpeed) -> other.velocity.set(other.velocity.x*0.01f, other.velocity.y, 0);
            }

            @Override
            public void draw(Canvas canvas, ImageStore imageStore){
                imageStore.drawScaledPixelImageWithCenterAndRotate(canvas, R.drawable.frc_rebuilt_net,
                        viewport.toPixelX(drawMX), viewport.toPixelY(startX - 0.015f),
                        viewport.toPixelSize(0.84f), viewport.toPixelSize(1.48f),
                        (isBlue) ? 0 : 180);
            }
        });
    }

    private void updateIntakeLabel(){
        final CanvasButton btn = btnIntake;
        if(btn == null) return;
        btn.setLabel(gp.getContext().getString(R.string.intake) + ((intakeOn) ? "ON" : "OFF"));
    }

    /** Robotu hem fizik dünyasına hem intake güncelleme listesine ekler */
    private RobotRebuilt addRobot(RobotRebuilt robot){
        robots.add(robot);
        return physic.addEntity(robot);
    }
    private void spawnBallGrid(float startX, float startZ, int columns, int rows){
        for(int c = 0; c < columns; c++){
            for(int r = 0; r < rows; r++){
                float x = startX + (c * BALL_SPACING);
                float z = startZ + (r * BALL_SPACING);
                physic.addEntity(new FuelBall(x, 0f, z));
            }
        }
    }
    private void spawnBallGridCentered(float centerX, float centerZ, int cols, int rows){
        spawnBallGrid(centerX - ((cols - 1) * BALL_SPACING) / 2f,
                centerZ - ((rows - 1) * BALL_SPACING) / 2f, cols, rows);
    }

    /** mevcut periyotun numarasını döndürür */
    public int getCurrentPeriod(){ return periodAt(time); }
    /** 'tick' anındaki (time değeri gibi, geriye sayan) periyot numarası */
    private static int periodAt(int tick){
        if(tick < 31 * 60){ return 6; }
        if(tick < 56 * 60){ return 5; }
        if(tick < 81 * 60){ return 4; }
        if(tick < 106 * 60){ return 3; }
        if(tick < 131 * 60){ return 2; }
        if(tick < 141 * 60){ return 1; }
        else return -1;
    }
    /** saniye cinsinden diğer periyota kalan süreyi döndürür */
    public int getRemainingTimeInPeriod(){
        int remainingTicks;

        if(time <= 31 * 60){ remainingTicks = time; }
        else if(time <= 55 * 60){ remainingTicks = time - (30 * 60); }
        else if(time <= 81 * 60){ remainingTicks = time - (55 * 60); }
        else if(time <= 106 * 60){ remainingTicks = time - (80 * 60); }
        else if(time < 131 * 60){ remainingTicks = time - (105 * 60); }
        else if(time < 141 * 60){ remainingTicks = time - (130 * 60); }
        else{ remainingTicks = 0; }
        if(remainingTicks < 0) remainingTicks = 0;

        //Tick değerini saniyeye çevirip döndürür
        return remainingTicks / 60;
    }
    public int getRedOutpostBallCount(){ return redOutpostCount; }
    public int getBlueOutpostBallCount(){ return blueOutpostCount; }
    public boolean isRedOutpostEmpty(){ return redOutpostCount == 0; }
    public boolean isBlueOutpostEmpty(){ return blueOutpostCount == 0; }
    public boolean isRedHubActive(){
        if(time < 0) return false; //otonomdan teleop'a geçiş beklemesi
        if(inAutonomous) return true;
        return isHubActiveInPeriod(false, getCurrentPeriod());
    }
    public boolean isBlueHubActive(){
        if(time < 0) return false;
        if(inAutonomous) return true;
        return isHubActiveInPeriod(true, getCurrentPeriod());
    }
    /** Teleop'ta verilen periyotta hub aktif mi? (kırmızı: 1, 2, 4, 6 - mavi: 1, 3, 5, 6) */
    private static boolean isHubActiveInPeriod(boolean blue, int period){
        switch(period){
            case 1: case 6: return true;
            case 2: case 4: return !blue;
            case 3: case 5: return blue;
            default: return false;
        }
    }
    public boolean isHubActive(boolean blue){ return (blue) ? isBlueHubActive() : isRedHubActive(); }

    /** Hub şu an aktifse 0, değilse aktif olmasına kalan süre (saniye); bir daha aktif olmayacaksa +sonsuz.
     *  (Teleop periyot tablosuna bakar, ticklere göre taranır: sık çağrı için ucuzdur ama bedava değildir.) */
    public float getSecondsUntilHubActive(boolean blue){
        if(isHubActive(blue)) return 0f;
        if(inAutonomous) return (AUTONOMOUS_AND_TELEOP_END_WAIT_TIME + time) / 60f; //geçiş beklemesi (time < 0); teleop'un ilk periyodunda iki hub da aktif
        for(int t = time - 1; t >= 0; t--)
            if(isHubActiveInPeriod(blue, periodAt(t))) return (time - t) / 60f;
        return Float.POSITIVE_INFINITY;
    }
    /** Hub şu an aktifse bu aktif aralığın bitmesine kalan süre (saniye, oyun biterse oyun sonuna kadar); aktif değilse 0.
     *  Atışın uçuş süresini hesaba katmak için: top inene kadar hub kapanırsa puan yazmaz. */
    public float getSecondsHubActiveRemaining(boolean blue){
        if(!isHubActive(blue)) return 0f;
        if(inAutonomous) return time / 60f; //otonom bitince (time < 0) geçiş beklemesinde hub kapanır
        for(int t = time - 1; t >= 0; t--)
            if(!isHubActiveInPeriod(blue, periodAt(t))) return (time - t) / 60f;
        return time / 60f;
    }
    public int getBlueAllianceScore(){ return blueAllianceScore; }
    public int getRedAllianceScore(){ return redAllianceScore; }
    /** gerçek saniyeyi döndürür (yani 60'a bölünmemiş halini) */
    public int getRealTime(){ return time; }
    public java.util.List<RobotRebuilt> getRobots(){ return robots; }
    /** true: otonom periyodu (ya da otonomdan teleop'a geçiş beklemesi) sürüyor. Botların beyni teleop başlayana kadar çalışmaz. */
    public boolean isInAutonomous(){ return inAutonomous; }
    /** Fizik dünyası: botlar yalnızca SORGU için kullanmalı (cisim ekleyip silme, konum değiştirme yok). */
    public Physic3D getPhysic(){ return physic; }
    /** Robotun yüksekliğine uygun yol bulma haritası (aynı yükseklikteki robotlar paylaşır; tek thread'den kullan). */
    public NavGrid getNavGrid(RobotRebuilt robot){
        NavGrid grid = navGrids.get(robot.height);
        if(grid == null){
            grid = NavGrid.build(physic, robot.height, Physic3D.Robot.ROBOT_SIZE / 2f);
            navGrids.put(robot.height, grid);
        }
        return grid;
    }
    /** Hub merkezinin x konumu (iki hub de sahanın x ortasında) */
    public static float getHubCenterX(){ return FIELD_WIDTH_METERS / 2f; }
    /** Hub merkezinin z konumu (mavi: büyük z tarafı, kırmızı: küçük z tarafı) */
    public static float getHubCenterZ(boolean blue){
        return (blue) ? FIELD_DEPTH_METERS - (ALLIANCE_ZONE_DEPTH + HUB_D/2f) : ALLIANCE_ZONE_DEPTH + HUB_D/2f;
    }
    /** Hub'a atış bölgesinin sınırı (z). Hendek çubuğunun tam orta z'si (= hub merkezinin z'si) ile aynı hizadan,
     *  robotun hendeğin altından geçip çıktıktan hemen sonrasını da kapsasın diye ROBOT_SIZE kadar nötr bölgeye doğru uzatılmıştır.
     *  Kırmızıda z <= bu değer, mavide z >= bu değer hub'a atış bölgesidir. */
    public static float getHubShootZoneLimitZ(boolean blue){
        float redLimit = getHubCenterZ(false) + Physic3D.Robot.ROBOT_SIZE;
        return (blue) ? FIELD_DEPTH_METERS - redLimit : redLimit;
    }

    @Override
    public void destroyGame(){
        if(physic != null)
            physic.entities.clear();
        physic = null;
        solidObstacles = new Physic3D.Obstacle[0];
        navGrids.clear();
        robots.clear();
        playerRobot = null;
        java.util.Arrays.fill(allRedOutpost, null);
        java.util.Arrays.fill(allBlueOutpost, null);
        allRedOutpost = null;
        allBlueOutpost = null;
        degreeStick = null;
        btnIntake = null;
        btnShot = null;
        joystick = null;
        indicatorScorePaint = null;
        indicatorTimePaint = null;
        for(int id : IDS) gp.imageStore.removeImage(id);
        gp.audioSystem.release();
        isPreloaded = false;
    }
    @Override
    public void reset(){
        if(physic == null) return;
        state = State.RUNNING;
        physic.resetAll();
        joystick.reset();
        degreeStick.reset();
        btnIntake.reset();
        btnShot.reset();
        intakeOn = false;
        shootOn = false;
        updateIntakeLabel();
        time = AUTONOMOUS_TIME;
        inAutonomous = true;
        blueAllianceScore = 0;
        redAllianceScore  = 0;

        //sahadaki tüm outpost'da olması gereken topları topla
        for(int i = 0; i < allRedOutpost.length; i++){
            physic.removeEntity(allRedOutpost[i]);
            physic.removeEntity(allBlueOutpost[i]);
        }
        redOutpostCount = blueOutpostCount = allRedOutpost.length;
        redOutpostCounter = blueOutpostCounter = 0;
    }

    @Override
    public int getTime(){ return -1; }
    @Override
    public int getCurrentScore(){ return -1; }
    @Override
    public int getMaxScore(){ return -1; }
    @Override
    public State getState(){ return state; }
    @Override
    public int getLogoTextureID(){ return -1; }

    public class FuelBall extends Physic3D.Ball{

        public static final float RADIUS = 0.07506f; //15 cm çap (0.075m yarıçap)

        //çizim: üstten görünüşte yükseklik, topun büyümesiyle ve zeminde bir gölgeyle gösterilir
        private static final float HEIGHT_DRAW_SCALE = 0.5f;  //her 1 m yükseklik için yarıçap +%50

        private final FRCGameRebuilt game = FRCGameRebuilt.this;

        public FuelBall(float startX, float startY, float startZ){
            super(startX, startY, startZ, 0f, 0.215f, 0.75f, RADIUS * 2f);
        }

        @Override
        public void draw(Canvas canvas, ImageStore imageStore){
            //ekran yatayı = z, ekran dikeyi = x
            float ballPxX = game.viewport.toPixelX(position.z);
            //noinspection SuspiciousNameCombination
            float ballPxY = game.viewport.toPixelY(position.x);
            //yükseldikçe daha büyük çiz ki oyuncu topun havada olduğunu anlasın
            float ballPxRadius = game.viewport.toPixelSize(RADIUS * (1f + HEIGHT_DRAW_SCALE * position.y));

            //topu ekrana daire olarak çiz
            imageStore.drawScaledPixelImageWithCenter(canvas, R.drawable.frc_rebuilt_fuelball,
                    ballPxX, ballPxY, ballPxRadius * 2, ballPxRadius * 2);
        }

        /** Topun yarı çapı */
        @Override public float getRadius(){ return RADIUS; }
        /** Yüzey merkezine bu kadar yakınsa (m) kayma yönü belirsizdir: dünyanın rastgelesinden bir yön seçilir */
        @Override public float getSlideCenterRadius(){ return 0.03f; }
        /** Bir yüzeyin (robot, engel) üstünde duran topun yüzeyin merkezinden uzağa kayma ivmesi (m/s²): üstte kalmaz */
        @Override public float getSurfaceSlideAccel(){return 4.0f; }
        /** Zemin üzerindeki yuvarlanma sürtünmesi */
        @Override public float getGroundFriction(){ return 3.0f; }
    }

    /** Atış tipi. Robotun konumuna göre belirlenir; sürücü/bot hedef seçemez. */
    public enum ShotMode{
        /** Bu konumdan atış yapılamaz */
        NONE,
        /** Kendi hub'ına (hub'ın tepesinin ortası) puan atışı */
        HUB,
        /** Nötr bölgeden, robotla aynı x'te kendi ittifak bölgesindeki sabit bir z'ye (throwTargetZ) zemine atış */
        ALLIANCE_THROW
    }

    public class RobotRebuilt extends Physic3D.Robot{

        //--------------------------------------STATICLER--------------------------------------
        public static final float DEFAULT_MAX_SHOOT_SPEED = 12f;
        /** Hub'ın önündeki (x ekseninde hub'la aynı hizadaki) yasak bandın yarı genişliği (m): nötr bölgeden kendi alanına atma bu bandın
         *  içindeyken yasak, çünkü top hub'a ve ağa çarpar. = ağın yarı genişliği + top yarıçapı + sapma payı. */
        public static final float HUB_FRONT_BAND_HALF_WIDTH = 1.4419f / 2f + FuelBall.RADIUS + 0.05f;
        private static final float SHOT_MIN_TIME  = 0.05f; //uçuş süresi taraması (s)
        private static final float SHOT_MAX_TIME  = 3.0f;
        private static final float SHOT_SCAN_STEP = 0.02f;
        private static final float SHOT_MAX_GAUSS = 2.5f;  //hata dağılımının kuyruğunu kes (sigma cinsinden)

        //--------------------------------------ALANLAR---------------------------------------

        //bu karede robotun tepesine inen toplar (updateIntake işler)
        private final ArrayList<FuelBall> landedOnTop = new ArrayList<>(); //burada tanımlamamın sebebi, robotlar her sezon yukarıdan yakıt alamayacak

        //----------------------------SHOOTER----------------------------
        /** Robot'un shooter'ı ne kadar dönebilir (radyan cinsinden)? Varsayılan 360 derece*/
        protected float shooterMaxTurn = (float)(360 * Math.PI / 180f);
        /** Robotun shooter'ı robot'tun ne kadar üstünde? */
        public float shooterHeight;
        /** Robot merkezi orijin olacak şekilde robot shooter'ının konumu */
        protected float shooterOffsetX = 0f, shooterOffsetZ = 0f;
        /** Tek bir atışta çoklu atabilir mi? */
        public boolean canShootMultiBall = false;
        /** Çoklu atışta bir salvoda en fazla kaç top çıkar (her atışta 1 ile bu sayı arası rastgele; intake'teki top sayısıyla da sınırlı). */
        public int maxMultiBallCount = 3;
        /** Çoklu atışta yan yana çıkan iki topun KENARLARI arasındaki en az boşluk (m). Fazlası rastgele. */
        public float multiBallMinGap = 0.03f;
        /** Çoklu atışta topların shooter hattından (ortadan) sağa/sola kayabileceği toplam genişlik (m): toplar bu genişlik içindeki
         *  rastgele konumlardan, aralarında en az multiBallMinGap kalacak şekilde çıkar. Varsayılan: robotun genişliği - top çapı. */
        public float multiBallSpreadWidth = ROBOT_SIZE - 2f * FuelBall.RADIUS;
        /** Namlunun robota göre azami top hızı (m/s). Hedef bunu gerektiriyorsa atış yapılamaz: dolaylı olarak azami atış mesafesidir. */
        public float maxShootSpeed = DEFAULT_MAX_SHOOT_SPEED;
        /** Atış hatası: yatay yönde (radyan) ve hızda (oran) standart sapma. 0 = kusursuz nişan. Robota özel ayarlanabilir.*/
        public float shootAngleSigma = (float)Math.toRadians(0.5f);
        public float shootSpeedSigma = 0.01f;
        /** canShootFrom'un engel testinde topun yarıçapına eklenen yatay güvenlik payı (m): atış hatası (sapma) yüzünden
         *  bir engelin (ağın kenarı, hub'ın kenarı) hemen yanından geçen sınırda atışlar "olur" sayılmasın. 0 = tam sınır. */
        public float shotClearance = 0.05f;
        /** true: nötr bölgedeyken (hub'ın önündeki bant hariç) topları kendi ittifak bölgesine fırlatabilir. */
        public boolean canThrowToAllianceArea = false;
        /** ALLIANCE_THROW atışının hedef z'si (kendi ittifak bölgesinde). Varsayılan: ittifak bölgesinin nötr bölgeye doğru çeyreği. */
        public float throwTargetZ;
        /** solveShot'un sonucu topun dünya hızı */
        private final com.badlogic.gdx.math.Vector3 shotVelocity = new com.badlogic.gdx.math.Vector3();

        //ÇİZİM
        private int bottomID, topID = -1;
        /** Çizim için içeri alınan topların robotun içine yerlerştirilirken ki sınırları (robotun ortası orijin olacak şekilde,
         * yani min'ler genel olarak negatif olamalı). */
        private float hopperMinX, hopperMinZ, hopperMaxX, hopperMaxZ;

        public final FRCGameRebuilt game = FRCGameRebuilt.this;
        public RobotBrain brain;

        public RobotRebuilt(float startX, float startY, float startZ, float startHeading, float robotHeight, int intakeCapacity, boolean isBlueAlliance,
                            float shooterDelay, float shooterAngle, float shooterHeight){
            super(startX, startY, startZ, startHeading, robotHeight, intakeCapacity, isBlueAlliance, shooterDelay, shooterAngle);
            if(shooterHeight + 0.02f < robotHeight)
                throw new IllegalArgumentException("Shooter robotan yukarıda olmalı: "+shooterHeight);
            this.shooterHeight = shooterHeight;
            this.throwTargetZ = (isBlueAlliance) ? FIELD_DEPTH_METERS - (ALLIANCE_ZONE_DEPTH * 0.9f) : (ALLIANCE_ZONE_DEPTH * 0.9f);

            float f = ROBOT_SIZE/2f - FuelBall.RADIUS * 2;
            setHopperCorners(-f, -f, f, f);

            bottomID = (isBlueAlliance) ? R.drawable.frc_rebuilt_robot_blue_temp : R.drawable.frc_rebuilt_robot_red_temp;
        }

        @Override
        protected void onEntityLanded(Physic3D.PhysicsEntity landed){
            if(!isTargetFuel(landed)) return;
            FuelBall ball = (FuelBall) landed;
            for(int i = 0; i < landedOnTop.size(); i++) if(landedOnTop.get(i) == ball) return;
            landedOnTop.add(ball);
        }

        @Override
        public void update(float dt){
            if(brain != null && !game.isInAutonomous() && game.getRealTime() > 0)
                brain.update(this, dt);
            super.update(dt);
        }

        @Override
        public void draw(Canvas canvas, ImageStore imageStore){
            //--------------------------------robot çizimi--------------------------------
            float robotPxX = viewport.toPixelX(position.z);
            float robotPxY = viewport.toPixelY(position.x + 0);
            float robotPxSize = viewport.toPixelSize(ROBOT_SIZE);

            canvas.save();
            //heading 0 = +x = ekranda yukarı ve +z'ye (sağa) doğru artar; robot gövdesi "sağa bakacak" çizildiği için
            //ekran açısı = 90° - heading, canvas.rotate ise saat yönünde pozitif: dönüş = heading - 90°
            canvas.rotate((float)Math.toDegrees(heading) - 90f, robotPxX, robotPxY);

            //robot'un en altı
            if(bottomID != -1) imageStore.drawScaledPixelImageWithCenter(canvas, bottomID, robotPxX, robotPxY, robotPxSize, robotPxSize);

            //intake
            for(int i = 0; i < getIntakeCount(); i++){
                float lx = stored[i].position.x, lz = stored[i].position.z;

                imageStore.drawScaledPixelImageWithCenter(canvas, R.drawable.frc_rebuilt_fuelball,
                        viewport.toPixelX(getShooterWorldZ(lx, lz)),
                        viewport.toPixelY(getShooterWorldX(lx, lz)),
                        viewport.toPixelSize(FuelBall.RADIUS * 2), viewport.toPixelSize(FuelBall.RADIUS * 2));
            }

            //intake'in üstündeki katman
            if(topID != -1)    imageStore.drawScaledPixelImageWithCenter(canvas, topID, robotPxX, robotPxY, robotPxSize, robotPxSize);

            if(com.novatron.novatronbiocore.Configs.DEBUG){
                float halfIntakeW = viewport.toPixelSize(INTAKE_WIDTH/2f);
                float intakeDepth = viewport.toPixelSize(INTAKE_DEPTH);
                canvas.drawRect(robotPxX + robotPxSize / 2f, robotPxY + halfIntakeW,
                        robotPxX + robotPxSize / 2f + intakeDepth, robotPxY - halfIntakeW,
                        gp.ui.fontDebug);
            }
            canvas.restore();
        }

        @Override
        public void stopAutonomous(){
            super.stopAutonomous();
            if(brain != null) brain.reset(this);
        }

        @Override
        public void updateIntake(){
            if(world == null) return;

            for(int i = 0; i < landedOnTop.size(); i++){
                FuelBall fuel = landedOnTop.get(i);
                if(fuel.getWorld() != world || isIntakeFull()) continue;

                if(world.removeEntity(fuel)) //true = topu biz aldık(başkası almalış)
                    takeFuelToIntake(fuel);
            }
            landedOnTop.clear();

            super.updateIntake();
        }

        @Override
        protected void takeFuelToIntake(Physic3D.PhysicsEntity fuel){
            super.takeFuelToIntake(fuel);
            fuel.position.x = Configs.nextFloat(world.random, hopperMinX, hopperMaxX);
            fuel.position.z = Configs.nextFloat(world.random, hopperMinZ, hopperMaxZ);
        }

        @Override
        protected void releaseAllIntakeFuels(){
            landedOnTop.clear();
            super.releaseAllIntakeFuels();
        }

        @Override
        public boolean isTargetFuel(Physic3D.PhysicsEntity e){
            return e instanceof FuelBall; //sadece FuelBall'ları al
        }

        @Override
        public float getFuelHalfSize(){ return FuelBall.RADIUS; }
        @Override
        public boolean isPlayerRobot(){ return playerRobot == this; }
        @Override
        public RobotRebuilt setAutoScript(AutoActions.Script autoScript){
            super.setAutoScript(autoScript); return this;
        }

        /** Robot hendeklerin altından geçebilecek kadar kısa mı? */
        public boolean canGoUnderTheTrench(){ return height < TRENCH_STICK_H; }

        //-------------------------------ZİNCİRLEME SETTERLAR-------------------------------
        public RobotRebuilt setMaxShootSpeed(float speed){
            if(!(speed > 0f)) throw new IllegalArgumentException("maxShootSpeed 0'dan büyük olmalı (m/s): " + speed);
            this.maxShootSpeed = speed; return this;
        }
        /** @param angleSigmaDegrees yatay yön hatası (derece, 0 = hatasız) @param speedSigma hız hatası (oran, 0.01 = %1; 0 = hatasız) */
        public RobotRebuilt setShootSpread(float angleSigmaDegrees, float speedSigma){
            if(!(angleSigmaDegrees >= 0f) || !(speedSigma >= 0f)) throw new IllegalArgumentException("Sapma negatif olamaz");
            this.shootAngleSigma = (float)Math.toRadians(angleSigmaDegrees);
            this.shootSpeedSigma = speedSigma; return this;
        }
        public RobotRebuilt setShotClearance(float clearance){ this.shotClearance = Math.max(0f, clearance); return this; }
        public RobotRebuilt setCanThrowToAllianceArea(boolean can){ this.canThrowToAllianceArea = can; return this; }
        /** @param z ALLIANCE_THROW'un hedef z'si; kendi ittifak bölgesinde olmalı */
        public RobotRebuilt setThrowTargetZ(float z){
            boolean inOwnZone = (isBlueAlliance) ? z >= FIELD_DEPTH_METERS - ALLIANCE_ZONE_DEPTH && z <= FIELD_DEPTH_METERS : z >= 0f && z <= ALLIANCE_ZONE_DEPTH;
            if(!inOwnZone) throw new IllegalArgumentException("Atma hedefi kendi ittifak bölgesinde olmalı: z=" + z);
            this.throwTargetZ = z; return this;
        }
        public RobotRebuilt setCanShootMultiBall(boolean can){
            canShootMultiBall = can;
            return setMaxShooterRotateAngle((float)Math.toRadians(5f)); //en fazla 5 derece açı farkı
        }
        /** Shooter'ı robotun üzerinde başka bir yere taşır (varsayılan: (0, 0)). Konum, ROBOT MERKEZİ orijin alınarak verilir:
         *  x ve z -ROBOT_SIZE/2 .. ROBOT_SIZE/2 aralığında. Eksenler: x robotun ön yönü, z ön yönün 90° ilerisi (heading 0'da dünya +x ve +z). */
        public RobotRebuilt setShooterPositionFromCenter(float x, float z){
            final float half = ROBOT_SIZE / 2f;
            if(!(x >= -half - 1e-4f && x <= half + 1e-4f) || !(z >= -half - 1e-4f && z <= half + 1e-4f))
                throw new IllegalArgumentException("Merkez orijinli shooter konumu -ROBOT_SIZE/2 ile ROBOT_SIZE/2 (" + half + ") arasında olmalı: (" + x + ", " + z + ")");
            this.shooterOffsetX = x;
            this.shooterOffsetZ = z;
            return this;
        }
        /** Robot atış yapabilmek için hedefe ile mutlak değer olarak en fazla kaç derece açı fark yapabilir? */
        public RobotRebuilt setMaxShooterRotateAngle(float radian){ shooterMaxTurn = radian; return this; }
        public RobotRebuilt setTextureIDs(int bottomID, int topID){ this.bottomID = bottomID; this.topID = topID; return this; }
        public RobotRebuilt setHopperCorners(float minX, float minZ, float maxX, float maxZ){
            this.hopperMinX = minX; this.hopperMinZ = minZ; this.hopperMaxX = maxX; this.hopperMaxZ = maxZ;
            return this;
        }

        //--------------------------------------SHOOTER--------------------------------------

        /** Shooter'ın varsayılan konumunun robot merkezine göre yerel x'i (robotun ön yönü). Bkz. shooterOffsetX. */
        public float getShooterOffsetX(){ return shooterOffsetX; }
        /** Shooter'ın varsayılan konumunun robot merkezine göre yerel z'si (ön yönün 90° ilerisi). Bkz. shooterOffsetX. */
        public float getShooterOffsetZ(){ return shooterOffsetZ; }

        /** Robota göre yerel (merkez orijinli, döndürülmemiş) bir noktanın, robot heading kadar döndürülünce DÜNYA x'ine olan KAYMASI
         *  (robot konumuna eklenir). Robot gerçek ya da varsayımsal bir yönde olabilsin diye yön parametredir. */
        public float rotateLocalX(float heading, float localX, float localZ){
            return localX * (float)Math.cos(heading) - localZ * (float)Math.sin(heading);
        }
        /** rotateLocalX'in z karşılığı. */
        public float rotateLocalZ(float heading, float localX, float localZ){
            return localX * (float)Math.sin(heading) + localZ * (float)Math.cos(heading);
        }

        /** Robotun üzerindeki yerel (merkez orijinli, döndürülmemiş) bir noktanın robotun ŞU ANKİ konum ve yönüne göre dünya x'i.
         *  Çoklu atışta shooter'ı yerelde sağa/sola kaydırıp bu metoda vererek her topun çıkış noktası bulunur. */
        public float getShooterWorldX(float localX, float localZ){ return position.x + rotateLocalX(heading, localX, localZ); }
        /** getShooterWorldX'in z karşılığı. */
        public float getShooterWorldZ(float localX, float localZ){ return position.z + rotateLocalZ(heading, localX, localZ); }
        /** Shooter'ın (varsayılan konumu) şu anki dünya x'i. */
        public float getShooterWorldX(){ return getShooterWorldX(shooterOffsetX, shooterOffsetZ); }
        /** Shooter'ın (varsayılan konumu) şu anki dünya z'si. */
        public float getShooterWorldZ(){ return getShooterWorldZ(shooterOffsetX, shooterOffsetZ); }
        /** Shooter'ın dünya y'si (topun çıkış tabanı): robot zemindeki konumu + shooterHeight. */
        public float getShooterWorldY(){ return position.y + shooterHeight; }

        /** Robot'un shooter'ı bu konumda atış atılacak yöne dönebilir mi, yoksa robotu döndürmek mi lazım? */
        public boolean shouldTurnTarget(){
            float shotHeading = getShotHeading();
            if(Float.isNaN(shotHeading)) return false; //atış yok (ShotMode.NONE), dönmeye gerek yok
            return Math.abs(getHeadingError(shotHeading)) > shooterMaxTurn;
        }

        private float throwHeading(){ return (isBlueAlliance) ? (float)(Math.PI / 2f) : -(float)(Math.PI / 2f); }

        /** (x, z) konumunda bu robot hangi atışı kullanırdı? Sadece konuma ve robot ayarına bakar; intake, bekleme, menzil, engel hesaba katılmaz. */
        public ShotMode getShotModeAt(float x, float z){
            final float limit = getHubShootZoneLimitZ(isBlueAlliance);
            if((isBlueAlliance) ? z >= limit : z <= limit) return ShotMode.HUB;

            if(!canThrowToAllianceArea) return ShotMode.NONE;
            //rakip ittifak bölgesi nötr bölge değil
            if((isBlueAlliance) ? z <= ALLIANCE_ZONE_DEPTH : z >= FIELD_DEPTH_METERS - ALLIANCE_ZONE_DEPTH) return ShotMode.NONE;
            //hub'ın hemen önü: atılan top hub'a/ağa çarpar
            if(Math.abs(x - getHubCenterX()) < HUB_FRONT_BAND_HALF_WIDTH) return ShotMode.NONE;
            return ShotMode.ALLIANCE_THROW;
        }

        /** Şu anki konumda atış tipi. */
        public ShotMode getShotMode(){ return getShotModeAt(position.x, position.z); }

        //son planlanan atış hedefi (planShot yazar)
        private float planFromX, planFromZ, planHeading;
        private float planX, planY, planZ;

        /** mode için robot (x, z)'deyken: atış yönünü (planHeading), o yöndeki shooter konumunu (planFrom*) ve hedefi (plan*) yazar.
         *  Yön, shooter'ın hedefe bakacağı yöndür: hub'da shooter hub'a bakar (shooter merkezde değilse yön robot merkezinden hub'a
         *  olan yönden biraz farklı olur, kısa bir yinelemeyle bulunur); atmada kendi alanımıza doğrudur. mode NONE olmamalı. */
        private void planShot(ShotMode mode, float x, float z){
            if(mode == ShotMode.HUB){
                final float hx = getHubCenterX(), hz = getHubCenterZ(isBlueAlliance);
                float h = (float)Math.atan2(hz - z, hx - x);
                float mx = x, mz = z;
                for(int i = 0; i < 5; i++){
                    mx = x + rotateLocalX(h, shooterOffsetX, shooterOffsetZ);
                    mz = z + rotateLocalZ(h, shooterOffsetX, shooterOffsetZ);
                    h = (float)Math.atan2(hz - mz, hx - mx);
                }
                planHeading = h; planFromX = mx; planFromZ = mz;
                planX = hx; planY = HUB_H; planZ = hz;
            }else{ //ALLIANCE_THROW: shooter'la aynı x, sabit z, zemin
                final float h = throwHeading();
                planHeading = h;
                planFromX = x + rotateLocalX(h, shooterOffsetX, shooterOffsetZ);
                planFromZ = z + rotateLocalZ(h, shooterOffsetX, shooterOffsetZ);
                planX = planFromX; planY = 0f; planZ = throwTargetZ;
            }
        }

        /** Şu anki konumdan atış yapılacaksa robotun bakması gereken yön (rad, 0 = +x, bkz. getHeadingError). Atış yoksa (NONE) NaN. */
        public float getShotHeading(){
            ShotMode mode = getShotMode();
            if(mode == ShotMode.NONE) return Float.NaN;
            planShot(mode, position.x, position.z);
            return planHeading;
        }

        /** Gerçek atış için robotun ŞU ANKİ yönüne göre shooter konumunu fx/fz'ye, hedefi plan*'a yazar. mode NONE olmamalı. */
        private void aimNow(ShotMode mode){
            fromX = getShooterWorldX(); fromZ = getShooterWorldZ();
            if(mode == ShotMode.HUB){
                planX = getHubCenterX(); planY = HUB_H; planZ = getHubCenterZ(isBlueAlliance);
            }else{
                planX = fromX; planY = 0f; planZ = throwTargetZ;
            }
        }
        private float fromX, fromZ;

        /** Robot şu an shoot() derse top atılır mı? (mod, yön (gerekiyorsa), bekleme, intake, menzil) */
        public boolean canShoot(){
            ShotMode mode = getShotMode();
            if(mode == ShotMode.NONE) return false;
            aimNow(mode);
            return canShoot(planX, planY, planZ, fromX, getShooterWorldY(), fromZ);
        }

        /** Bulunduğu yere göre tek atışı yapar: hub bölgesinde hub'a, nötr bölgede (canThrowToAllianceArea ise) kendi alanına atar.
         *  Başka yerdeyken, yön tutmuyorsa (shouldTurnTarget), menzil yetmiyorsa, bekleme sürüyorsa ya da intake boşsa hiçbir şey yapmaz. */
        @Override
        public boolean shoot(){
            ShotMode mode = getShotMode();
            if(mode == ShotMode.NONE) return false;
            aimNow(mode);

            return shoot(planX, planY, planZ, fromX, getShooterWorldY(), fromZ);
        }

        /** Sabit atış açısıyla (shooterAngle) top, namludan (dx, dy, dz) kadar ötedeki hedefe İNERKEN ulaşsın diye gereken
         * dünya hızını bulur ve shotVelocity'ye yazar. Hedef bir noktadır (topun TABANI o yükseklikten geçer).
         * <br>
         * Nişan alma: shooter dönen bir taret gibidir (robotun yönünden bağımsız yatayda hedefe çevrilir), açısı sabittir; hızı ayarlanır.
         * Robot hareket halindeyse bu hesaba katılır (top robotun hızını devralır, taret buna göre öne/yana nişan alır).
         * <br>
         * Matematik: uçuş süresi T için topun dünya yatay hızı (D/T) olmalı; robota göre yatay hız w = |D/T - vRobot|, dikey hız
         * vy = w·tan(açı). Hedef yüksekliğinde olma koşulu: tan·|D - vRobot·T| - g/2·(T² + DT·T) - dy = 0 (DT, fizik adımı:
         * dünyadaki yerçekimi yarı-örtük Euler olduğu için g·DT·T/2 kadarlık ayrık düzeltme). Tek köklü olmak zorunda olmadığından
         * T taranır, işaret değişimleri ikiye bölmeyle inceltilir; kökler arasından top HEDEFE İNERKEN gelen ve robota göre
         * hızı maxShootSpeed'i aşmayan en yavaş atış seçilir.
         *
         * @return false: ulaşılamaz (çok uzak/yüksek, çok yakın, namlu hızı yetmez)
         */
        private boolean solveShot(float dx, float dy, float dz){
            return solveShot(dx, dy, dz, velocity.x, velocity.z);
        }

        /** solveShot'un robot hızı verilebilen hâli (canShootFrom hipotetik konumda hızı 0 alır). */
        private boolean solveShot(float dx, float dy, float dz, float rvx, float rvz){
            final float cos = (float)Math.cos(shooterAngle), tan = (float)Math.tan(shooterAngle);

            boolean found = false;
            float bestSpeed = Float.MAX_VALUE;

            float prevT = SHOT_MIN_TIME;
            float prevF = shotError(dx, dy, dz, prevT, tan, rvx, rvz);
            for(float t = SHOT_MIN_TIME + SHOT_SCAN_STEP; t <= SHOT_MAX_TIME + 1e-4f; t += SHOT_SCAN_STEP){
                float f = shotError(dx, dy, dz, t, tan, rvx, rvz);

                if(prevF > 0f && f <= 0f){ //kök top hedef yüksekliğini bu aralıta geçiyor
                    float lo = prevT, hi = t;

                    for(int i = 0; i < 24; i++){
                        float mid = (lo + hi) * 0.5f;
                        if(shotError(dx, dy, dz, mid, tan, rvx, rvz) > 0f) lo = mid;
                        else hi = mid;
                    }
                    final float T = (lo + hi) * 0.5f;

                    float ex = dx - rvx * T, ez = dz - rvz * T;
                    float w = (float) Math.sqrt(ex * ex + ez * ez) / T; //robota göre yatay hız
                    float vy = w * tan;
                    float speed = w / cos;                              //robota göre toplam namlu hızı

                    //hedefe inerken gelmeli (yükselirken değil) ve namlu bu hızı verebilmeli
                    if(vy - Physic3D.GRAVITY * T < 0f && speed <= maxShootSpeed && speed < bestSpeed){
                        found = true;
                        bestSpeed = speed;
                        shotVelocity.set(dx / T, vy, dz / T);
                    }
                }
                prevT = t;
                prevF = f;
            }
            return found;
        }

        /** T anında topun hedef yüksekliğine göre yüksekliği (sıfır = hedefte). Bkz. solveShot. */
        private float shotError(float dx, float dy, float dz, float t, float tan, float rvx, float rvz){
            float ex = dx - rvx * t, ez = dz - rvz * t;
            return tan * (float) Math.sqrt(ex * ex + ez * ez)
                    - 0.5f * Physic3D.GRAVITY * (t * t + DT * t) - dy;
        }

        @Override
        protected boolean canShoot(float targetX, float targetY, float targetZ, float fromX, float fromY, float fromZ){
            if(!super.canShoot(targetX, targetY, targetZ, fromX, fromY, fromZ)) return false;
            float dx = targetX - fromX;
            float dz = targetZ - fromZ;

            //shooter oraya dönebiliyor mu?
            float targetAngle = (float)Math.atan2(dz, dx);
            if(Math.abs(getHeadingError(targetAngle)) > shooterMaxTurn) return false;

            return solveShot(dx, targetY - fromY, dz);
        }

        /** Planlama sorgusu (bot beyni için): robot (x, z)'de zeminde DURURKEN, o konumdaki atış tipiyle (getShotModeAt) atış yaparsa top
         * hedefine ulaşır mı? Atış tipinin izin vermesi (bölge, canThrowToAllianceArea, hub önü bandı), menzil, namlu hızı (maxShootSpeed),
         * hedefe inerek varma koşulu (shoot ile aynı hesap) VE atış yolunun üzerindeki sabit engeller (file/ağ, kule, hendek...) dikkate
         * alınır: top yolda bir engele çarparsa false. Bekleme süresi, mermi sayısı ve robotun şu anki yönü dikkate ALINMAZ
         * (beyin oraya gidip hedefe döner). Robotun/topun durumunu değiştirmez.
         * Not: gerçek atış (shoot) engele çarpmayı fizikte yaşar; bu sorgu sadece atışa gitmeden önce bilmek içindir.
         */
        public boolean canShootFrom(float x, float z){
            ShotMode mode = getShotModeAt(x, z);
            if(mode == ShotMode.NONE) return false;
            planShot(mode, x, z);
            final float muzzleY = shooterHeight; //robot zeminde: namlunun (topun tabanı) yüksekliği
            if(!solveShot(planX - planFromX, planY - muzzleY, planZ - planFromZ, 0f, 0f)) return false;
            return !isShotObstructed(planFromX, muzzleY, planFromZ, shotVelocity.x, shotVelocity.y, shotVelocity.z, planY);
        }

        /** canShootFrom'un sadece hub puan atışı olan hâli: (x, z) hub atış bölgesinde ve oradan hub'a atış yapılabiliyor mu? */
        public boolean canScoreFrom(float x, float z){
            return getShotModeAt(x, z) == ShotMode.HUB && canShootFrom(x, z);
        }

        /** canShootFrom'un sadece alanına atma (ALLIANCE_THROW) olan hâli. */
        public boolean canThrowFrom(float x, float z){
            return getShotModeAt(x, z) == ShotMode.ALLIANCE_THROW && canShootFrom(x, z);
        }

        /** Top (x0, y0, z0)'dan v hızıyla çıkıp hedef yüksekliğine (targetY) İNENE kadar sabit bir engele çarpar mı?
         * Fizikle aynı adımda ve sırada simüle edilir (DT, yatay konum, sonra yarı-örtük Euler dikey). Engel testi
         * topun yarıçapı + shotClearance kadar yatayda şişirilmiş dikdörtgenle yapılır (top hitbox'ı sekizgen, bu hafif
         * muhafazakâr). Yükseklik aralığı aynen alınır: hedefin tam üstünden inen top hub'ın üstünü engel saymaz. */
        private boolean isShotObstructed(float x0, float y0, float z0, float vx, float vy, float vz, float targetY){
            final float R = FuelBall.RADIUS, ballHeight = R * 2f, reach = R + shotClearance;
            float x = x0, y = y0, z = z0;
            final int maxSteps = (int)((SHOT_MAX_TIME + 1f) / DT);

            for(int step = 0; step < maxSteps; step++){
                x += vx * DT;
                z += vz * DT;
                vy -= Physic3D.GRAVITY * DT;
                y += vy * DT;

                if(vy < 0f && y <= targetY) return false; //hedef yüksekliğine ulaştı

                for(final Physic3D.Obstacle o : solidObstacles){
                    if(y >= o.position.y + o.height || y + ballHeight <= o.position.y)
                        continue; //y aralıkları örtüşmüyor

                    float lx = x - o.position.x, lz = z - o.position.z;
                    if(o.startHeading != 0f){ //dönük engel: topu engelin eksenlerine çevir (heading değişmez, startHeading = heading)
                        float c = (float) Math.cos(o.startHeading), sn = (float) Math.sin(o.startHeading);
                        lx = lx * c + lz * sn;
                        lz = -lx * sn + lz * c;
                    }
                    if(Math.abs(lx) < o.width / 2f + reach && Math.abs(lz) < o.depth / 2f + reach)
                        return true;
                }
            }
            return false;
        }

        @Override
        protected boolean launch(float dx, float dy, float dz, float fromX, float fromY, float fromZ){
            if(world == null || intakeCount <= 0) return false;
            if(!solveShot(dx, dy, dz)) return false;

            float vx = shotVelocity.x, vy = shotVelocity.y, vz = shotVelocity.z;

            //atış hatası (kapalıysa rastgele sayı tüketilemez)
            if(shootAngleSigma > 0f){
                float a = clampGauss((float) world.random.nextGaussian()) * shootAngleSigma;
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                float rz = vx * sin + vz * cos;
                vx = vx * cos - vz * sin;
                vz = rz;
            }
            if(shootSpeedSigma > 0f){
                float k = 1f + clampGauss((float) world.random.nextGaussian()) * shootSpeedSigma;
                vx *= k; vy *= k; vz *= k;
            }

            if(!canShootMultiBall) return respawnBallInIntake(fromX, fromY, fromZ, vx, vy, vz);

            shootMultiBall(vx, vy, vz);
            return true;
        }

        /** Birden çok topu paralel bir şekilde fırlatır. */
        private void shootMultiBall(float vx, float vy, float vz){
            final float fromY = getShooterWorldY();
            final float[] offsets = pickMultiBallOffsets();
            for(float offset : offsets){
                final float lx = shooterOffsetX;
                if(!respawnBallInIntake(getShooterWorldX(lx, offset), fromY, getShooterWorldZ(lx, offset), vx, vy, vz))
                    break;
            }
        }
        /** Bu salvonun top sayısını (1..maxMultiBallCount; intake'teki top ve genişliğe sığan top sayısıyla sınırlı) rastgele seçer ve her
         *  topun shooter hattından yan kaymasını (yerel z, m, küçükten büyüğe) verir: kayma [-W/2, W/2] içinde rastgele, komşu toplar
         *  arası merkez mesafesi en az 2R + multiBallMinGap. */
        private float[] pickMultiBallOffsets(){
            final float spacing = 2f * FuelBall.RADIUS + multiBallMinGap;
            final float width = multiBallSpreadWidth;
            final int fit = (width <= 0f) ? 1 : (int)Math.floor(width / spacing + 1e-4f) + 1; //genişliğe en fazla kaç top sığar
            final int max = Math.max(1, Math.min(maxMultiBallCount, Math.min(intakeCount, fit)));
            final int n = 1 + world.random.nextInt(max);

            //n rastgele sayı [0, L] içinde seçilip sıralanır, i. sayıya i*spacing eklenir: aralar en az spacing, fazlası rastgele
            final float L = Math.max(0f, width - (n - 1) * spacing);
            final float[] u = new float[n];
            for(int i = 0; i < n; i++) u[i] = world.random.nextFloat() * L;
            java.util.Arrays.sort(u);
            for(int i = 0; i < n; i++) u[i] = -width / 2f + u[i] + i * spacing;
            return u;
        }

        /** Topu verilen değerler ile intake'ten çıkarıp dünyaya koyar. Eğer Intake'te
         * top kalmadıysa false döndürür. */
        private boolean respawnBallInIntake(float x, float y, float z, float vx, float vy, float vz){
            if(intakeCount - 1 < 0) return false; //hiç top kalmadı
            FuelBall ball = (FuelBall)stored[--intakeCount];
            stored[intakeCount] = null;
            ball.respawn(x, y, z, vx, vy, vz);
            world.addEntity(ball);
            return true;
        }

        private float clampGauss(float v){
            return Math.max(-SHOT_MAX_GAUSS, Math.min(SHOT_MAX_GAUSS, v));
        }
    }
}