
package nat.myc;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Rect;
import android.health.connect.datatypes.Device;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.StaleObjectException;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import okhttp3.ConnectionPool;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

@RunWith(AndroidJUnit4.class)
public class ToolPlayGame {
    private static final String TAG            = "KTESTK_K";
//    private static final String PKG_MAIN       = "com.devroq.cashhero";
//    private static final String ACT_MAIN       = "com.devroq.cashhero.ui.main.MainActivity";
//    private static final String PKG_GAME       = "com.devroq.chberryshoot";
    private static final String PKG_MAIN       = "com.skyoutlet.F2P";
    private static final String ACT_MAIN       = "com.skyoutlet.funplay.ui.main.MainActivity";
    private static final String PKG_GAME       = "com.skyoutlet.F2PKnifeUp";
    private static final long   LAUNCH_TIMEOUT = 25_000; // ms
    private static final long   FIND_TIMEOUT   = 20_000; // ms
    private static final long   SCROLL_PAUSE   = 600;    // ms
    static final long ACTIVE_MIN_MS = 35 * 60_000;  // 30 phút
    static final long ACTIVE_MAX_MS = 50 * 60_000;  // 40 phút
    static final long BREAK_MIN_MS  =  8 * 60_000;  // 4 phút
    static final long BREAK_MAX_MS  =  13 * 60_000;  // 5 phút
    private static String SERIAL;
    private long startTime;       // thời gian bắt đầu tool
    private long endTime;         // thời gian kết thúc
    private int totalAds = 0;     // tổng số quảng cáo gặp
    private int passedAds = 0;    // tổng số quảng cáo pass
    private int failedAds = 0;    // tổng số quảng cáo fail
    private String imageId = null; // lưu id ảnh khi chụp
    private static JSONObject extraData = new JSONObject();   // JSON object tổng hợp
    static long nowMs() { return SystemClock.uptimeMillis(); }
    static long randBetween(long a, long b) {
        long span = Math.max(1, b - a + 1);
        return a + ThreadLocalRandom.current().nextLong(span);
    }
    static final class SessionBreaker {
        private long nextCutoffAt = nowMs() + randBetween(ACTIVE_MIN_MS, ACTIVE_MAX_MS);

        // Chỉ về Home và đợi. KHÔNG force-stop, KHÔNG tự mở lại app.
        void maybeTakeBreak(UiDevice d) throws Exception {
            long now = nowMs();
            if (now < nextCutoffAt) return;

            long breakMs = randBetween(BREAK_MIN_MS, BREAK_MAX_MS);
            //Log.i("KTESTK", "⏸ Nghỉ " + (breakMs/1000) + "s (Home)…");

            try { d.pressHome(); } catch (Throwable t) { Log.w("KTESTK", "Home fail: " + t); }
            SystemClock.sleep(breakMs);

            // lên lịch ca tiếp theo
            nextCutoffAt = nowMs() + randBetween(ACTIVE_MIN_MS, ACTIVE_MAX_MS);
            throw new Exception("Nghỉ ngơi xong");
            //Log.i("KTESTK", "🔁 Hết nghỉ, tiếp tục. Ca kế tiếp trong ~" + ((nextCutoffAt - nowMs())/1000) + "s");
        }
    }
    HandlePoint handlePoint = new HandlePoint();
    Long startTime_playads = nowMs();
    int range_x = 60 * 1000;
    int range_y = 2*60*1000;
    Long durationTime = (long) getRandom(range_x,range_y);
    public void playerAds(Instrumentation ins, UiDevice d) throws Exception {
        //Log.d(TAG,"Đếm ngược: "+ (nowMs() - startTime_playads));
        if(nowMs() - startTime_playads < durationTime){
            return;
        }
        startTime_playads = nowMs();
        durationTime = (long) getRandom(range_x,range_y);
        if (!d.hasObject(By.pkg(PKG_MAIN).depth(0))) {
            Log.d(TAG, "App chính chưa foreground -> khởi động " + PKG_MAIN + "/" + ACT_MAIN);
            Intent intent = new Intent();
            intent.setClassName(PKG_MAIN, ACT_MAIN);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            ins.getContext().startActivity(intent);
            boolean ok = d.wait(Until.hasObject(By.pkg(PKG_MAIN).depth(0)), LAUNCH_TIMEOUT);
            Log.d(TAG, ok ? "Đã vào app chính." : "KHÔNG vào được app chính.");
        }
        swipeUp(d);

        BySelector watchVideoBtnSel = By.res(PKG_MAIN + ":id/btnAction").text("Watch ads");

        UiObject2 watchBtn = d.wait(Until.findObject(watchVideoBtnSel), 2000);
        if (watchBtn == null) {
            throw new Exception("Không xem quảng cáo được");
        }

        Rect r = watchBtn.getVisibleBounds();
        if (r.width() > 0 && r.height() > 0) {
            int x = r.centerX();
            int y = r.centerY();
            humanTap(getRandom(x-5,x+5),getRandom(y-5,y+5));
        }

        BySelector adWebViewSel = By.clazz("android.webkit.WebView");
        boolean adAppeared = d.wait(Until.hasObject(adWebViewSel), 2000);
        if (!adAppeared) {
            throw new Exception("Không xem quảng cáo được");
        }
        myTick=true;
        handleAds(d,125000);
        throw new Exception("Đã xử lí quảng cáo xong");
    }
    private Long duration_modeplay = (long) (10 * 60 * 1000);
    private Long duration_modeads = (long) (30 * 60 * 1000);
    private Long deadline_mode = nowMs() + duration_modeads;
    private int current_mode = 4;
    @Test
    public void runPlayGame() throws Exception {
        startTime = System.currentTimeMillis();

        extraData.put("start_time", startTime);
        extraData.put("total_ads", totalAds);
        extraData.put("passed_ads", passedAds);
        extraData.put("failed_ads", failedAds);
        extraData.put("image_id", imageId);

        Bundle args = InstrumentationRegistry.getArguments();
        for (String key : args.keySet()) {
            Object value = args.get(key);
            Log.d(TAG, "ARG: " + key + " = " + value);
        }
        SERIAL = args.getString("serial", "UNKNOWN");
        Log.d(TAG, "Serial truyền từ adb: " + SERIAL);
        final SessionBreaker breaker = new SessionBreaker();
        while (true){
            try {
                var ins = InstrumentationRegistry.getInstrumentation();
                UiDevice d = UiDevice.getInstance(ins);
                Log.d(TAG, "Bắt đầu runPlayGame()");
                // Bảo đảm app chính foreground (khởi động nếu cần)
                if (!d.hasObject(By.pkg(PKG_MAIN).depth(0))) {
                    Log.d(TAG, "App chính chưa foreground -> khởi động " + PKG_MAIN + "/" + ACT_MAIN);
                    Intent intent = new Intent();
                    intent.setClassName(PKG_MAIN, ACT_MAIN);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    ins.getContext().startActivity(intent);
                    boolean ok = d.wait(Until.hasObject(By.pkg(PKG_MAIN).depth(0)), LAUNCH_TIMEOUT);
                    Log.d(TAG, ok ? "Đã vào app chính." : "KHÔNG vào được app chính.");
                } else {
                    Log.d(TAG, "App chính đã ở foreground.");
                }
                SystemClock.sleep(getRandom(6000,10000));
                Log.d(TAG, "Tìm nút btnPlay (thứ 2) bằng res + clazz, auto-scroll...");
                Log.d(TAG, "Đã bấm nút mở mini-game từ app chính.");
                //cashhero
                //pressAndRelease(getRandom(780,1304), getRandom(2061,2292), /*size=*/0.01f, /*holdMs=*/60);
                //f2p
                pressAndRelease(getRandom(570,866), getRandom(1981,2262), /*size=*/0.01f, /*holdMs=*/60);
                // 2) Đợi mini-game mở: package foreground + Game view (content-desc="Game view")
                Log.d(TAG, "Chờ package mini-game foreground: " + PKG_GAME);
                if (!waitForPackage(d, PKG_GAME, LAUNCH_TIMEOUT)) {
                    Log.d(TAG, "Không thấy package game foreground. Kết thúc.");
                    throw new Exception("Không thấy package game foreground.");
                }
                Log.d(TAG, "Package game đã foreground. Chờ Game view...");

                BySelector gameViewSel = By.desc("Game view");
                UiObject2 gameView = d.wait(Until.findObject(gameViewSel), FIND_TIMEOUT);
                if (gameView == null) {
                    Log.d(TAG, "Không thấy 'Game view', có thể bị quảng cáo che. Thử handleAds...");
                    // Đánh dấu để handleAds biết cần xử lý
                    myTick = true;
                    // Gọi hàm xử lý quảng cáo trong khoảng 60 giây (hoặc tùy bạn chỉnh)
                    handleAds(d, 191_919);
                    // Sau khi handleAds xong, thử tìm lại Game View một lần nữa
                    gameView = d.wait(Until.findObject(gameViewSel), FIND_TIMEOUT);
                    // Nếu vẫn không thấy thì mới thực sự coi là lỗi và ném Exception
                    if (gameView == null) {
                        Log.d(TAG, "Vẫn không thấy 'Game view' sau khi thử dọn dẹp quảng cáo. Kết thúc lượt.");
                        throw new Exception("Timeout: Không tìm thấy Game View (ngay cả khi đã handleAds)");
                    }
                }
                Log.d(TAG, "ĐÃ THẤY Game view.");
                // Đợi 7 giây theo yêu cầu trước khi bấm Play trong game
                Log.d(TAG, "Đợi 7 giây trước khi bấm Play theo toạ độ...");
                SystemClock.sleep(7_000);
                //cashhero
                //pressAndRelease(getRandom(401,1019), getRandom(1700,1892), /*size=*/0.01f, /*holdMs=*/80);
                //f2p
                pressAndRelease(getRandom(421,1031), getRandom(1706,1901), /*size=*/0.01f, /*holdMs=*/80);
                // Log.d(TAG, "Play trong game %=(" + rx + "," + ry + ") -> (" + realX + "," + realY + ") (press-hold-release)");
                // Chạm nhẹ Game view để chắc chắn focus input
                gameView = d.findObject(gameViewSel); // refresh
                if (gameView != null) {
                    Rect gv = gameView.getVisibleBounds();
                    pressAndRelease(getRandom(gv.centerX() - 200, gv.centerX() + 200), getRandom(gv.centerY() - 100, gv.centerY() + 100), /*size=*/0.01f, /*holdMs=*/60);
                    SystemClock.sleep(600);
                    Log.d(TAG, "Đã chạm Game view để lấy focus.");
                }
                // ===== vòng chơi chính =====
                for (int i = 0; i > -1; i++) {
                    breaker.maybeTakeBreak(d);
                    // Nếu Game view biến mất => có thể là overlay quảng cáo
                    if (!isGameViewVisible(d)) {
                        Log.d(TAG, "Game view biến mất trước dao #" + (i + 1) + " -> handle quảng cáo");
                        myTick = true;
                        handleAds(d, /*timeoutMs*/ 191_919); // tối đa 120s để thoát quảng cáo
//                        handleAds(d, 20_000);
                        // Sau khi xử lý, chờ Game view quay lại
                        boolean back = waitForGameView(d, FIND_TIMEOUT);
                        Log.d(TAG, back ? "Game view đã trở lại sau quảng cáo." : "KHÔNG thấy Game view sau khi xử lý quảng cáo.");
                        if (!back) {
                            Log.d(TAG, "Back = false1");
                            break;
                        }
                    }
                    // Lấy lại toạ độ theo màn hình hiện tại (trung tâm Game view)
                    UiObject2 gvNow = d.findObject(gameViewSel);
                    if (gvNow == null) {
                        Log.d(TAG, "Game view null ngay trước khi ném -> thử handle quảng cáo rồi thoát vòng.");
                        myTick=true;
                        handleAds(d, 191_919);
//                        handleAds(d, 20_000);
                        if (!waitForGameView(d, 8_000)){
                            Log.d(TAG, "Back = false2");
                            break;
                        }
                        gvNow = d.findObject(gameViewSel);
                        if (gvNow == null){
                            Log.d(TAG, "Back = false3");
                            break;
                        }
                    }
                    if (nowMs()  > deadline_mode) {
                        if(current_mode == 10){
                            current_mode = 4;
                            deadline_mode = nowMs() + getRandom((int) (duration_modeads-60 * 1000), (int) (duration_modeads+60 * 1000));
                        } else if(current_mode == 4){
                            current_mode = 10;
                            deadline_mode = nowMs() + getRandom((int) (duration_modeplay-60 * 1000), (int) (duration_modeplay+60 * 1000));
                        }

                    }
                    if (i % current_mode == 0) { //nhấn trong vùng play
                        //cashhero
                        //pressAndRelease(getRandom(401,1019), getRandom(1700,1892), randomFloat(0.04f, 0.09f), /*holdMs=*/getRandom(60, 210));
                        //f2p
                        pressAndRelease(getRandom(421,1031), getRandom(1706,1901), randomFloat(0.04f, 0.09f), /*holdMs=*/getRandom(60, 210));
                    } else {
                        int x = getRandom(50, d.getDisplayWidth() - 50);
                        int y = getRandom((int) (d.getDisplayHeight() * 0.15), (int) (d.getDisplayHeight() * 0.5));
                        pressAndRelease(x, y, /*size=*/randomFloat(0.04f, 0.09f), /*holdMs=*/getRandom(60, 200));
                    }
                    int chance = ThreadLocalRandom.current().nextInt(100);
                    int wait;
                    if (chance < 80) {
                        wait = ThreadLocalRandom.current().nextInt(250, 500);
                    } else {
                        wait = ThreadLocalRandom.current().nextInt(501, 701);
                    }
                    SystemClock.sleep(wait);
                }
                Log.d(TAG, "Kết thúc vòng ném dao (có xử lý quảng cáo).");
            } catch (Exception e) {
                Log.e(TAG, e.toString());
                Log.e(TAG, "lỗi vào đây");
//                d.executeShellCommand("am force-stop "+PKG_GAME);
            }
            SystemClock.sleep(getRandom(2000, 4000));
        }
    }
    private int clickXYAndReturnIfNeeded(UiDevice d, int x, int y) throws Exception {
        Log.d(TAG, "clickXYAndReturnIfNeeded: (" + x + "," + y + ")");
//        pressAndRelease(x, y, /*size=*/0.01f, /*holdMs=*/80);
        humanTap(x,y);
        SystemClock.sleep(getRandom(500,700)); // chờ UI phản hồi

        if (!d.hasObject(By.pkg(PKG_GAME).depth(0))) {
            SystemClock.sleep(getRandom(1200,2000));
            Log.d(TAG, "clickXYAndReturnIfNeeded: đã rời game -> pressBack() tối đa 3 lần");
            for (int i = 0; i < 3; i++) {
                d.pressBack();
                SystemClock.sleep(getRandom(500,1000));
                if (d.hasObject(By.pkg(PKG_GAME).depth(0))) {
                    Log.d(TAG, "clickXYAndReturnIfNeeded: quay lại game sau back #" + (i + 1));
                    return 1;
                }
            }
        }
        return 0;
    }
    boolean myTick = false;
    public class Point  {
        public int x;
        public int y;
        public int score;
        Point(int x, int y){
            this.x = x;
            this.y = y;
            this.score = 0;
        }
        Point(){
            this.x = 0;
            this.y = 0;
            this.score = 0;
        }
    }
    public class HandlePoint{
        private List<Point> pointsResults = new ArrayList<>();
        HandlePoint(){
        }
        public boolean loopRightPoint(UiDevice d) throws Exception {
            int i = 0;
            for (Point p : pointsResults) {
                int x = getRandom(p.x - 5, p.x + 5);
                int y = getRandom(p.y - 5,p.y + 5);
                Log.d(TAG,"Nhấn nút "+ i++ +" trong cache : "+x+","+y);
                clickXYAndReturnIfNeeded(d, x, y);
                if(!isGameViewVisible(d)){
                    d.pressBack();
                    SystemClock.sleep(getRandom(300,600));
                } else {
                    return true;
                }
            }
            return false;
        }
        public boolean addPointRight(int x, int y) {
            long bestD2 = Long.MAX_VALUE;
            Point best = null;
            for (Point p : pointsResults) {
                long dx = (long) x - p.x;
                long dy = (long) y - p.y;
                long d2 = dx * dx + dy * dy;
                if (d2 < bestD2 && d2 <= 48*48) {
                    bestD2 = d2;
                    best = p;
                }
            }
            // 2) Nếu có điểm đủ gần -> gộp
            if (best != null) {
                best.x = (int) Math.round((best.x + x) / 2.0);
                best.y = (int) Math.round((best.y + y) / 2.0);
                return true;
            }
            // 3) Không có điểm nào gần:
            if (pointsResults.size() < 5) {
                pointsResults.add(new Point(x, y));
            } else {
                // ĐÃ ĐỦ 6: thay thế theo một policy đơn giản.
                // Ví dụ: thay phần tử cuối (hoặc điểm có score thấp nhất nếu bạn có 'score').
                pointsResults.set(pointsResults.size() - 1, new Point(x, y));
            }
            return false;
        }
    }
    private static boolean isLikelyCloseButton(Rect br, UiDevice device) {
        if (br == null) return false;
        int w = device.getDisplayWidth();
        int h = device.getDisplayHeight();
        // 1) Ở vùng phía trên màn hình (top band)
        boolean inTopBand = br.centerY() < (h * 0.20);
        // 2) Nằm ở góc trái hoặc góc phải
        boolean inLeftCorner  = br.centerX() <= (w * 0.20);
        boolean inRightCorner = br.centerX() >= (w * 0.80);
        // 3) Kích thước nhỏ (tránh các ảnh lớn ở giữa)
        boolean small = br.width() <= (w * 0.20) && br.height() <= (h * 0.1);
        // 4) Không quá sát mép trên (tránh gesture bar/edge)
        int edgePad = 0;
        boolean notTooEdge = br.top > edgePad && br.left > edgePad && br.right < (w - edgePad);
        return inTopBand && (inLeftCorner || inRightCorner) && small && notTooEdge;
    }
    private List<Rect> findByText(UiDevice device, List<String> texts){
        List<Rect> res = new ArrayList<>();
        for (String t : texts) {
            UiObject2 obj = device.findObject(By.text(t));
            if (obj != null) {
                // Lấy bounding rectangle của element
                Rect rect = obj.getVisibleBounds();
                res.add(rect);
            }
        }
        return res;
    }
    private List<Rect> findAdImageBounds(UiDevice device) {
        // ① Pattern match nhiều class (kể cả AppCompat*)
        Pattern classes;
        try {
            classes = getAdClassPatternFromServer(PKG_MAIN);
        } catch (Exception e) {
            Log.e(TAG, "Không lấy được pattern từ server, dùng mặc định", e);
            classes = Pattern.compile(".*(Image(View)?|ImageButton|Button|View|Image|ImageView|TextView)$");
        }

        Pattern closeIdPattern = Pattern.compile(".*close.*", Pattern.CASE_INSENSITIVE);
        // ② Chờ UI ổn định
        device.waitForIdle(2000);

        Set<String> dedup = new LinkedHashSet<>();
        List<Rect> rects = new ArrayList<>();

        // ③ Lấy tất cả node match pattern class
        long start = System.currentTimeMillis();
        long maxWait = 15_000; // chỉnh tùy case

        List<UiObject2> nodes = Collections.emptyList();

        while (System.currentTimeMillis() - start < maxWait) {
            nodes = device.findObjects(By.clazz(classes));

            if (nodes != null && !nodes.isEmpty()) {
                Log.d(TAG, "Tìm thấy " + nodes.size() + " node");
                break;
            }

            SystemClock.sleep(300);
        }

        if (nodes == null || nodes.isEmpty()) {
            Log.w(TAG, "Không có node ads");
            return rects;
        }

//
//        // ④ Lấy tất cả nút close
//        List<UiObject2> nodes_close = device.findObjects(By.res(closeIdPattern));
//        device.waitForIdle(2000);

//        nodes.addAll(nodes_close);

        for (UiObject2 n : nodes) {
            Rect b = new Rect();
            try {
                if (n.getContentDescription() != null || n.getClassName() != null) {
                    b = n.getVisibleBounds();
                }
            }catch (StaleObjectException e) {
                Log.w(TAG, "Node đã biến mất, bỏ qua");
                continue;
            }
            if (b.width() > 0 && b.height() > 0) {
                String key = b.left + "," + b.top + "," + b.right + "," + b.bottom;
                if (dedup.add(key)) {
                    rects.add(new Rect(b));
                }
            }
        }
        return rects;
    }
    private Pattern getAdClassPatternFromServer(String pkgName) throws Exception {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
                .protocols(Arrays.asList(Protocol.HTTP_1_1))
                .build();
        // Tạo URL với package
        String url = "http://160.25.81.154:9000/api/v1/game-button-configs/by-package/" + pkgName;
        Request request = new Request.Builder()
                .url(url)
                .get()
                .addHeader("Connection", "close")
                .build();
        int maxRetries = 3;
        for (int retry = 0; retry < maxRetries; retry++) {
            try (Response response = client.newCall(request).execute()) {

                if (!response.isSuccessful()) {
                    throw new Exception("HTTP " + response.code());
                }
                String json = response.body().string();
                JSONObject obj = new JSONObject(json);
                String patternStr = obj.getString("selector_pattern");
                Log.d(TAG, "Nhận class pattern từ server: " + patternStr);
                return Pattern.compile(patternStr);

            } catch (IOException e) {
                if (retry == maxRetries - 1) {
                    throw new Exception(
                            "Không lấy được class pattern sau " + maxRetries + " lần thử", e);
                }
                Thread.sleep(500);
            }
        }
        // fallback an toàn
        return Pattern.compile(".*(Image(View)?|ImageButton|Button|View|Image|ImageView|TextView)$");
    }
    private List<String> getAdButtonTextsFromServer(String pkgName) throws Exception {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
                .protocols(Arrays.asList(Protocol.HTTP_1_1))
                .build();
        // URL gửi kèm package
        String url = "http://160.25.81.154:9000/api/v1/game-close-texts/by-package/" + pkgName;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .addHeader("Connection", "close")
                .build();
        int maxRetries = 3;
        for (int retry = 0; retry < maxRetries; retry++) {
            try (Response response = client.newCall(request).execute()) {

                if (!response.isSuccessful()) {
                    throw new Exception("HTTP " + response.code());
                }
                String json = response.body().string();
                JSONObject obj = new JSONObject(json);

                // Giả sử server trả về JSON dạng:
                // { "texts": ["See next","Stay and continue","Continue","See Next"] }
                JSONArray textsJson = obj.getJSONArray("texts");
                List<String> texts = new ArrayList<>();
                for (int i = 0; i < textsJson.length(); i++) {
                    texts.add(textsJson.getString(i));
                }

                Log.d(TAG, "Nhận texts từ server: " + texts);
                return texts;

            } catch (IOException e) {
                if (retry == maxRetries - 1) {
                    throw new Exception(
                            "Không lấy được texts từ server sau " + maxRetries + " lần thử", e);
                }
                Thread.sleep(500); // delay trước khi retry
            }
        }

        // fallback an toàn (hardcode)
        return new ArrayList<>(Arrays.asList("See next", "Stay and continue", "Continue", "See Next","X","x"));
    }

    private void handleAds(UiDevice d, long timeoutMs) throws Exception {
        try {
            long deadline = SystemClock.uptimeMillis() + timeoutMs;
            SystemClock.sleep(2000);
            if (!d.hasObject(By.pkg(PKG_GAME).depth(0))) {
                Log.d(TAG, "Màn hình nhảy sang trang khác");
                d.pressBack();
            }
//            if (d.hasObject(By.pkg(PKG_GAME).depth(0)) && !isScreenBusy(d)) {
//                Log.d(TAG, "Nhấn vào màn hình để tiếp tục quảng cáo");
//                int x = getRandom(50, d.getDisplayWidth() - 50);
//                int y = getRandom((int) (d.getDisplayHeight() * 0.15), (int) (d.getDisplayHeight() * 0.5));
//                humanTap(x,y);
//            }
            if (myTick) {
                Log.d(TAG, "Đợi lần đầu");
                SystemClock.sleep(getRandom(16868,28686));
                Log.d(TAG, "Đợi xong");
                d.pressBack();
                myTick = false;
            }
            Log.d(TAG, "Bắt đầu lặp");
            while (SystemClock.uptimeMillis() < deadline) {
                if (isGameViewVisible(d)) {
                    totalAds++;                              // <<< MỚI: cộng tổng quảng cáo
                    passedAds++;                             // <<< MỚI: cộng quảng cáo pass
                    extraData.put("total_ads", totalAds);    // <<< MỚI: cập nhật JSON
                    extraData.put("passed_ads", passedAds);  // <<< MỚI: cập nhật JSON
                    return;
                }
                Log.d(TAG, "Loop HandlePoint");
                if (handlePoint.loopRightPoint(d)) {
                    return;
                }
                Log.d(TAG, "Tìm tất cả nút");

                List<Rect> rects = findAdImageBounds(d);
                List<Rect> res = new ArrayList<>();
                Log.d(TAG, "Lọc tất cả nút");
                for (Rect r : rects) {
                    if (isLikelyCloseButton(r, d)) {
                        res.add(r);
                    }
                }
                Log.d(TAG, "Số lượng nút: " + res.size());
                Log.d(TAG, "Sort tất cả nút");
                res.sort((r1, r2) -> Integer.compare(r2.left, r1.left));
                //Log.d(TAG, "Số lượng nút bấm: " + res.size());
                int i = 0;
                for (Rect r : res) {
                    int x = r.centerX();
                    int y = r.centerY();
                    int xx = getRandom(x - 5, x + 5);
                    int yy = getRandom(y - 5, y + 5);
                    Log.d(TAG, "Bấm nút thứ: " + i++ + " tại: (" + xx + "," + yy + ")");
                    clickXYAndReturnIfNeeded(d, xx, yy);
                    if (isGameViewVisible(d)) {
                        Log.d(TAG, "Lưu vào mảng điểm: (" + xx + "," + yy + ")");
                        handlePoint.addPointRight(xx, yy);
                        return;
                    } else {
                        d.pressBack();
                    }
                }
                List<String> texts; // khai báo trước try, fallback rỗng
                try {
                    texts = getAdButtonTextsFromServer(PKG_MAIN);
                } catch (Exception e) {
                    Log.e(TAG, "Không lấy được texts từ server, dùng text mặc định", e);
                    texts = new ArrayList<>(Arrays.asList("See next", "Stay and continue", "Continue", "See Next","X","x"));
                }
                List<Rect> findText = findByText(d, texts);
                for (Rect r : findText) {
                    clickXYAndReturnIfNeeded(d, getRandom(r.centerX() - 5, r.centerX() + 5), getRandom(r.centerY() - 5, r.centerY() + 5));
                    if (isGameViewVisible(d)) {
                        return;
                    }
                    Log.d(TAG, "Nghỉ sau khi click text trong khoảng 10-15 ms");
                    SystemClock.sleep(getRandom(10000, 15000));
                }
            }
            if (!isGameViewVisible(d)) {
                Log.e(TAG, "Hết timeout quảng cáo → vào chế độ DEBUG");

                totalAds++;                                // <<< MỚI: cộng tổng quảng cáo
                failedAds++;                               // <<< MỚI: cộng quảng cáo fail
                extraData.put("total_ads", totalAds);      // <<< MỚI: cập nhật JSON
                extraData.put("failed_ads", failedAds);    // <<< MỚI: cập nhật JSON

                Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
                // 2. [CHANGE 2] Logic chọn thư mục thông minh (External -> Internal)
                File cacheDir = context.getExternalCacheDir();
                if (cacheDir == null) {
                    cacheDir = context.getCacheDir(); // Fallback
                }

                // 3. [CHANGE 3] Tạo File một lần duy nhất ở ngoài
                String screenshotName = "screenshot.png";
                File screenshotFile = new File(cacheDir, screenshotName);

                // Gọi hàm chụp (Đã sửa để nhận File)
                boolean success = takeSafeScreenshot(d, screenshotFile);

                if (success) {
                    // 3️⃣ Upload và lấy imageId
                    try {
                        imageId = uploadScreenshotAndGetId(screenshotFile);       // <<< imageId từ server
                        extraData.put("image_id", imageId);                       // <<< lưu vào extraData
                        Log.d(TAG, "Upload thành công, imageId = " + imageId);
                    } catch (Exception e) {
                        Log.e(TAG, "Upload screenshot thất bại", e);
                    }
                } else {
                    Log.e(TAG, "Chụp màn hình thất bại, không gửi ảnh");
                }

                boolean reported = false;
                while (!reported) {
                    try {
                        endTime = System.currentTimeMillis();
                        extraData.put("end_time", endTime);
                        sendSerialLogToServer(SERIAL, "Lỗi", extraData, PKG_MAIN);
                        reported = true; // gửi thành công → thoát vòng lặp
                    } catch (Exception e) {
                        Log.e(TAG, "Không gửi được log, thử lại sau 5s", e);
                        SystemClock.sleep(5000); // chờ 5 giây trước khi thử lại
                    }
                }
                int adminStatus = 1;
                while (adminStatus == 1) {
                    try {
                        adminStatus = getAdminDebugStatus();
                    } catch (Exception e) {
                        Log.e(TAG, "Không lấy được trạng thái admin, tiếp tục giữ debug", e);
                        SystemClock.sleep(10000);
                        continue;
                    }
                    if (adminStatus == 0) {
                        Log.e(TAG, "Admin tắt debug → throw Exception");
                        throw new Exception("Thoát debug quảng cáo theo yêu cầu admin");
                    }
                    Log.d(TAG, "Admin giữ debug → giữ nguyên màn hình");
                    SystemClock.sleep(10000);
                }
            }
        } catch (Exception e){
            Log.d(TAG, e.getMessage());
        }
    }
    private String uploadScreenshotAndGetId(File screenshotFile) throws Exception {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
                .protocols(Arrays.asList(Protocol.HTTP_1_1))
                .build();

        // Multipart body để upload file
        RequestBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                        "files",
                        screenshotFile.getName(),
                        RequestBody.create(screenshotFile, MediaType.parse("image/png"))
                )
                .build();

        Request request = new Request.Builder()
                    .url("http://160.25.81.154:9000/api/v1/images/")
                .post(body)
                .addHeader("Connection", "close")
                .build();

        int maxRetries = 3;

        for (int retry = 0; retry < maxRetries; retry++) {
            try (Response response = client.newCall(request).execute()) {

                if (!response.isSuccessful()) {
                    throw new Exception("HTTP " + response.code());
                }

                String resp = response.body().string();
                JSONObject json = new JSONObject(resp);

                // Lấy id từ response: data[0].id
                JSONArray dataArr = json.getJSONArray("data");
                if (dataArr.length() > 0) {
                    JSONObject first = dataArr.getJSONObject(0);
                    return first.getString("id"); // <<< Đây là imageId
                } else {
                    throw new Exception("Response API không có data");
                }

            } catch (IOException e) {
                if (retry == maxRetries - 1) {
                    throw new Exception("Không upload được ảnh sau " + maxRetries + " lần", e);
                }
                Thread.sleep(500); // delay trước khi thử lại
            }
        }

        return null; // Không bao giờ tới đây, nhưng để compiler yên tâm
    }


    public static boolean takeSafeScreenshot(@NonNull UiDevice d, @NonNull File destFile) {
        // 1. Lấy thư mục cha của file đích
        File parentDir = destFile.getParentFile();
        // 2. Kiểm tra và tạo thư mục nếu chưa tồn tại
        if (parentDir != null && !parentDir.exists()) {
            if (!parentDir.mkdirs()) {
                Log.e(TAG, "Không tạo được thư mục: " + parentDir.getAbsolutePath());
                return false;
            }
        }
        Log.d(TAG, "Đang lưu screenshot vào: " + destFile.getAbsolutePath());
        // 3. Thực hiện chụp màn hình
        boolean success = d.takeScreenshot(destFile);

        if (!success) {
            Log.e(TAG, "Chụp màn hình thất bại (Có thể do FLAG_SECURE của quảng cáo)");
        } else {
            Log.d(TAG, "Chụp màn hình thành công");
        }

        return success;
    }
    public void extraDataToServer() throws Exception {
        String status = "Thống kê";
        boolean reported = false;
        while (!reported) {
            try {
                endTime = System.currentTimeMillis();
                extraData.put("end_time", endTime);
                sendSerialLogToServer(SERIAL,status, extraData, PKG_MAIN );
                Log.e(TAG, "Đã gửi thống kê thành công");
                reported = true; // gửi thành công → thoát vòng lặp
            } catch (Exception e) {
                Log.e(TAG, "Không gửi được log, thử lại sau 5s", e);
                SystemClock.sleep(5000); // chờ 5 giây trước khi thử lại
            }
        }
    }
    private void sendSerialLogToServer(
            String serial,
            String status,
            JSONObject extraData,
            String gamePackage
    ) throws Exception {

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
                .protocols(Arrays.asList(Protocol.HTTP_1_1))
                .build();

        // ========= Build JSON body =========
        JSONObject jsonBody = new JSONObject();
        jsonBody.put("serial", serial);
        jsonBody.put("status", status);
        jsonBody.put("game_package", gamePackage);
        jsonBody.put("extra_data", extraData);

        MediaType JSON
                = MediaType.parse("application/json; charset=utf-8");

        RequestBody body = RequestBody.create(
                jsonBody.toString(),
                JSON
        );

        Request request = new Request.Builder()
                .url("http://160.25.81.154:9000/api/v1/report")
                .post(body)
                .addHeader("Connection", "close")
                .build();

        int maxRetries = 3;

        for (int retry = 0; retry < maxRetries; retry++) {
            try (Response response = client.newCall(request).execute()) {

                if (!response.isSuccessful()) {
                    throw new IOException("HTTP " + response.code()
                            + " - " + response.message());
                }

                Log.d(TAG, "Gửi log thành công | serial=" + serial
                        + " | status=" + status);
                Log.d(TAG, "Payload: " + jsonBody.toString());

                return; // thành công → thoát hàm

            } catch (IOException e) {

                Log.e(TAG, "Lần thử " + (retry + 1)
                        + " gửi log thất bại", e);

                if (retry == maxRetries - 1) {
                    throw new Exception(
                            "Không gửi được SERIAL + LOG sau "
                                    + maxRetries + " lần thử", e);
                }

                Thread.sleep(500); // delay trước khi retry
            }
        }
    }


    private int getAdminDebugStatus() throws Exception {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
                .protocols(Arrays.asList(Protocol.HTTP_1_1))
                .build();

        Request request = new Request.Builder()
                .url("http://160.25.81.154:9000/api/v1/debug-status")
                .get()
                .addHeader("Connection", "close")
                .build();

        int maxRetries = 3;

        for (int retry = 0; retry < maxRetries; retry++) {
            try (Response response = client.newCall(request).execute()) {

                if (!response.isSuccessful()) {
                    throw new Exception("HTTP " + response.code());
                }

                String json = response.body().string();
                JSONObject obj = new JSONObject(json);

                // expected: { "debug_ads": 0 | 1 }
                return obj.getInt("debug_ads");

            } catch (IOException e) {
                if (retry == maxRetries - 1) {
                    throw new Exception(
                            "Không lấy được trạng thái debug từ admin sau "
                                    + maxRetries + " lần thử", e);
                }
                Thread.sleep(500);
            }
        }
        return 1; // mặc định GIỮ debug
    }


    public int getRandom(int x_min, int x_max){
        Random random = new Random();
        return random.nextInt(x_max - x_min + 1) + x_min;
    }
    private boolean isGameViewVisible(UiDevice d) {
        final long TIMEOUT_MS = 1500; // 3 giây, bạn chỉnh theo nhu cầu
        try {
            return d.wait(Until.hasObject(By.desc("Game view")), TIMEOUT_MS);
        } catch (Exception e) {
//            Log.w(TAG, "isGameViewVisible: error = " + e);
            return false;
        }
    }
    private boolean waitForGameView(UiDevice d, long timeoutMs) {
        return d.wait(Until.hasObject(By.desc("Game view")), timeoutMs);
    }

    /** Swipe up từ ~80%H -> ~30%H. */
    private void swipeUp(UiDevice d) {
        int w = d.getDisplayWidth();
        int h = d.getDisplayHeight();
        int startX = w / 2;
        int startY = (int) (h * 0.80);
        int endX   = w / 2;
        int endY   = (int) (h * 0.30);
        Log.d(TAG, "Swipe up: (" + startX + "," + startY + ") -> (" + endX + "," + endY + ")");
        d.swipe(startX, startY, endX, endY, /*steps*/18);
    }
    /** Swipe down từ ~30%H -> ~80%H. */

    /** Chờ package foreground (heuristic đủ dùng cho Unity). */
    private boolean waitForPackage(UiDevice d, String pkg, long timeoutMs) {
        long end = SystemClock.uptimeMillis() + timeoutMs;
        int poll = 0;
        while (SystemClock.uptimeMillis() < end) {
            boolean onPkg = d.hasObject(By.pkg(pkg).depth(0));
            Log.d(TAG, "Đợi package '" + pkg + "' foreground... poll=" + (poll++) + " -> " + onPkg);
            if (onPkg) return true;
            SystemClock.sleep(350);
        }
        return false;
    }

    // =========================== Low-level touch: press / release / combined ===========================

    /** Tạo MotionEvent chung. */
    private static MotionEvent buildMotionEvent(int action, long downTime,
                                                float x, float y,
                                                float pressure, float size) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[1];
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties();
        pp.id = 0;
        pp.toolType = MotionEvent.TOOL_TYPE_FINGER;
        props[0] = pp;

        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[1];
        MotionEvent.PointerCoords pc = new MotionEvent.PointerCoords();
        pc.x = x;
        pc.y = y;
        pc.pressure = pressure;
        pc.size = size;
        pc.orientation = 0f;
        coords[0] = pc;

        long eventTime = SystemClock.uptimeMillis();

        return MotionEvent.obtain(
                downTime, eventTime, action,
                /*pointerCount*/1, props, coords,
                /*metaState*/0, /*buttonState*/0,
                /*xPrecision*/1f, /*yPrecision*/1f,
                /*deviceId*/0, /*edgeFlags*/0,
                InputDevice.SOURCE_TOUCHSCREEN, /*flags*/0
        );
    }
    private static float dpToPx(float dp) {
        float density = ApplicationProvider
                .getApplicationContext().getResources().getDisplayMetrics().density;
        return dp * density;
    }
    private static float randomFloat(float min, float max) {
        return min + ThreadLocalRandom.current().nextFloat() * (max - min);
    }

    public static boolean humanTap(float x, float y) {
        try {
            Instrumentation inst = InstrumentationRegistry.getInstrumentation();
            var ui = inst.getUiAutomation();

            // ---- 1) Random hoá vị trí trong bán kính 1–3dp
            float jitterDp =  randomFloat(1f, 3.1f);
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            float dx = (float)(Math.cos(angle) * dpToPx(jitterDp));
            float dy = (float)(Math.sin(angle) * dpToPx(jitterDp));
            float x0 = x + dx;
            float y0 = y + dy;

            // ---- 2) Các tham số “giống người”
            int holdMs   = ThreadLocalRandom.current().nextInt(60, 161);   // 60–160ms
            int preMs    = ThreadLocalRandom.current().nextInt(6, 15);     // DOWN→MOVE
            int postMs   = ThreadLocalRandom.current().nextInt(150, 351);  // sau UP chờ UI
            float size   = randomFloat(0.05f, 0.12f);
            float slopPx = ViewConfiguration.get(inst.getTargetContext()).getScaledTouchSlop();
            float microMove = Math.min(dpToPx(0.5f) + ThreadLocalRandom.current().nextFloat() * dpToPx(0.5f),
                    Math.max(1f, slopPx * 0.3f)); // < touch slop

            long downTime = SystemClock.uptimeMillis();

            // ---- 3) ACTION_DOWN (áp lực tăng nhẹ)
            MotionEvent evDown = obtainTouch(
                    MotionEvent.ACTION_DOWN, downTime, SystemClock.uptimeMillis(),
                    x0, y0, /*pressure=*/0.6f, size
            );
            ui.injectInputEvent(evDown, true);
            evDown.recycle();

            // ---- 4) (tuỳ chọn) 1 MOVE rất nhỏ sau preMs
            SystemClock.sleep(preMs);
            float x1 = x0 + (ThreadLocalRandom.current().nextBoolean() ? microMove : -microMove);
            float y1 = y0 + (ThreadLocalRandom.current().nextBoolean() ? microMove : -microMove);
            MotionEvent evMove = obtainTouch(
                    MotionEvent.ACTION_MOVE, downTime, SystemClock.uptimeMillis(),
                    x1, y1, /*pressure=*/0.7f, size
            );
            ui.injectInputEvent(evMove, true);
            evMove.recycle();

            // ---- 5) Giữ một khoảng tự nhiên
            SystemClock.sleep(holdMs);

            // ---- 6) ACTION_UP (áp lực về 0)
            MotionEvent evUp = obtainTouch(
                    MotionEvent.ACTION_UP, downTime, SystemClock.uptimeMillis(),
                    x1, y1, /*pressure=*/0f, size
            );
            ui.injectInputEvent(evUp, true);
            evUp.recycle();

            // ---- 7) Đợi UI phản hồi tự nhiên
            SystemClock.sleep(postMs);
            return true;
        } catch (Exception e) {
            // Log nếu cần
            return false;
        }
    }
    private static MotionEvent obtainTouch(int action, long downTime, long eventTime,
                                           float x, float y, float pressure, float size) {
        MotionEvent.PointerProperties[] pp = new MotionEvent.PointerProperties[1];
        MotionEvent.PointerProperties p0 = new MotionEvent.PointerProperties();
        p0.id = 0;
        p0.toolType = MotionEvent.TOOL_TYPE_FINGER;
        pp[0] = p0;

        MotionEvent.PointerCoords[] pc = new MotionEvent.PointerCoords[1];
        MotionEvent.PointerCoords c0 = new MotionEvent.PointerCoords();
        c0.x = x;
        c0.y = y;
        c0.pressure = pressure;
        c0.size = size;
        pc[0] = c0;

        return MotionEvent.obtain(
                downTime,
                eventTime,
                action,
                1,          // pointerCount
                pp,
                pc,
                0,          // metaState
                0,          // buttonState
                1.0f,       // xPrecision
                1.0f,       // yPrecision
                0,          // deviceId
                0,          // edgeFlags
                InputDevice.SOURCE_TOUCHSCREEN, // source
                0           // flags
        );
    }
    /** Gửi ACTION_DOWN (nhấn). Trả về downTime để dùng cho ACTION_UP. */
    private static long pressDown(float x, float y, float size) throws Exception {
        var ui = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        long downTime = SystemClock.uptimeMillis();
        MotionEvent down = buildMotionEvent(MotionEvent.ACTION_DOWN, downTime, x, y, /*pressure=*/randomFloat(0.7f, 0.9f), size);
//        Log.d(TAG, "pressDown tại (" + x + "," + y + "), size=" + size + ", downTime=" + downTime);
        try {
            ui.injectInputEvent(down, true);
        } finally {
            down.recycle();
        }
        return downTime;
    }
    /** Gửi ACTION_UP (thả), sử dụng cùng downTime với lần nhấn. */
    private static void releaseUp(float x, float y, float size, long downTime) throws Exception {
        var ui = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        MotionEvent up = buildMotionEvent(MotionEvent.ACTION_UP, downTime, x, y, /*pressure=*/0.0f, size);
//        Log.d(TAG, "releaseUp tại (" + x + "," + y + "), size=" + size + ", downTime=" + downTime);
        try {
            ui.injectInputEvent(up, true);
        } finally {
            up.recycle();
        }
    }

    /** Nhấn-giữ-thả như người. */
    private static void pressAndRelease(float x, float y, float size, int holdMs) throws Exception {
        long t0 = pressDown(x, y, size);
        SystemClock.sleep(Math.max(holdMs, 25)); // giữ 1 chút
        releaseUp(x, y, size, t0);
    }
    @SuppressWarnings("unused")
    private static int dp(float dps) {
        DisplayMetrics dm = Resources.getSystem().getDisplayMetrics();
        return (int) (dps * dm.density + 0.5f);
    }
}

