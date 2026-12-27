package com.shatyuka.zhiliao;

import com.shatyuka.zhiliao.hooks.AnswerAd;
import com.shatyuka.zhiliao.hooks.AnswerListAd;
import com.shatyuka.zhiliao.hooks.AppUpdateBlock;
import com.shatyuka.zhiliao.hooks.Article;
import com.shatyuka.zhiliao.hooks.AutoRefresh;
import com.shatyuka.zhiliao.hooks.CashEntry;
import com.shatyuka.zhiliao.hooks.CommentAd;
import com.shatyuka.zhiliao.hooks.CustomFilter;
import com.shatyuka.zhiliao.hooks.ExternLink;
import com.shatyuka.zhiliao.hooks.FeedAd;
import com.shatyuka.zhiliao.hooks.FeedTopHotBanner;
import com.shatyuka.zhiliao.hooks.FollowButton;
import com.shatyuka.zhiliao.hooks.FollowDiscoverFriend;
import com.shatyuka.zhiliao.hooks.FullScreen;
import com.shatyuka.zhiliao.hooks.HeadZoneBanner;
import com.shatyuka.zhiliao.hooks.HotBanner;
import com.shatyuka.zhiliao.hooks.IHook;
import com.shatyuka.zhiliao.hooks.LaunchAd;
import com.shatyuka.zhiliao.hooks.LiveButton;
import com.shatyuka.zhiliao.hooks.MineHybridView;
import com.shatyuka.zhiliao.hooks.NavButton;
import com.shatyuka.zhiliao.hooks.NavRes;
import com.shatyuka.zhiliao.hooks.NextAnswer;
import com.shatyuka.zhiliao.hooks.RedDot;
import com.shatyuka.zhiliao.hooks.SearchAd;
import com.shatyuka.zhiliao.hooks.SearchPurify;
import com.shatyuka.zhiliao.hooks.ShareAd;
import com.shatyuka.zhiliao.hooks.StatusBar;
import com.shatyuka.zhiliao.hooks.Tag;
import com.shatyuka.zhiliao.hooks.TemplateAdView;
import com.shatyuka.zhiliao.hooks.ThirdPartyLogin;
import com.shatyuka.zhiliao.hooks.TopActivityTab;
import com.shatyuka.zhiliao.hooks.TopAudioButton;
import com.shatyuka.zhiliao.hooks.VIPBanner;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

public class HookTest {
    static class PackageInfo {
        String name;
        String channel;
        int versionCode;
        ClassLoader classLoader;
    }

    interface TestAutoRefreshCallback {}

    abstract static class TestAutoRefreshReason {}

    static class TestAutoRefreshManager {
        @SuppressWarnings("unused")
        private void automaticGate(long elapsed, int threshold,
                                   TestAutoRefreshCallback callback,
                                   TestAutoRefreshReason reason) {}

        @SuppressWarnings("unused")
        private void manualRefresh(boolean force) {}

        @SuppressWarnings("unused")
        private void loadMore(String nextUrl) {}
    }

    static LinkedList<PackageInfo> packageInfos = new LinkedList<>();

    static {
        System.out.println((new File("")).getAbsolutePath());
        File path = new File("test");
        File[] files = path.listFiles();
        List<File> testFiles = new ArrayList<>();
        if (files != null)
            Collections.addAll(testFiles, files);

        String externalTestJar = System.getenv("ZHILIAO_TEST_JAR");
        if (externalTestJar != null && !externalTestJar.isEmpty())
            testFiles.add(new File(externalTestJar));

        for (File file : testFiles) {
            try {
                String fileName = file.getName();
                int index1 = fileName.lastIndexOf(".");
                int index2 = fileName.lastIndexOf(" ");
                if (!"jar".equalsIgnoreCase(fileName.substring(index1 + 1)))
                    continue;
                PackageInfo packageInfo = new PackageInfo();
                packageInfo.name = fileName.substring(0, index2);
                packageInfo.channel = packageInfo.name.toLowerCase(Locale.ROOT).contains("play")
                        ? "play" : "domestic";
                packageInfo.versionCode = Integer.parseInt(fileName.substring(index2 + 1, index1));
                packageInfo.classLoader = new Dex2JarClassLoader(new URL[]{file.toURI().toURL()});
                packageInfos.add(packageInfo);
            } catch (Throwable e) {
                e.printStackTrace();
            }
        }
    }

    public static void resetState(Class<? extends IHook> clazz) throws IllegalAccessException {
        Field[] fields = clazz.getDeclaredFields();
        for (Field field : fields) {
            if (Modifier.isStatic(field.getModifiers())) {
                Class<?> type = field.getType();
                if (type == Class.class || type == Method.class || type == Field.class) {
                    field.setAccessible(true);
                    field.set(null, null);
                }
            }
        }
    }

    /** @noinspection RedundantSuppression*/
    @SuppressWarnings("deprecation")
    void checkHook(IHook hook) {
        checkHook(hook, 0);
    }

    /**
     * dex2jar sometimes copies DEX-only top-level static/final interface flags into JVM
     * class access flags. ART accepts the original DEX, but the JVM rejects the converted
     * class before compatibility tests can inspect it. Normalize only those impossible JVM
     * flag combinations while leaving methods, fields and bytecode untouched.
     */
    static final class Dex2JarClassLoader extends URLClassLoader {
        Dex2JarClassLoader(URL[] urls) {
            super(urls);
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            URL resource = findResource(name.replace('.', '/') + ".class");
            if (resource == null)
                return super.findClass(name);
            try (InputStream input = resource.openStream()) {
                byte[] bytes = input.readAllBytes();
                byte[] normalized = normalizeClassAccess(bytes);
                return defineClass(name, normalized, 0, normalized.length);
            } catch (IOException | IllegalArgumentException error) {
                throw new ClassNotFoundException(name, error);
            }
        }

        private static byte[] normalizeClassAccess(byte[] bytes) {
            ClassReader reader = new ClassReader(bytes);
            ClassWriter writer = new ClassWriter(0);
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override
                public void visit(int version, int access, String name, String signature,
                                  String superName, String[] interfaces) {
                    super.visit(version, legalAccess(access), name, signature, superName, interfaces);
                }

                @Override
                public void visitInnerClass(String name, String outerName, String innerName, int access) {
                    super.visitInnerClass(name, outerName, innerName, legalAccess(access));
                }

                private int legalAccess(int access) {
                    access &= ~Opcodes.ACC_STATIC;
                    if ((access & Opcodes.ACC_ABSTRACT) != 0)
                        access &= ~Opcodes.ACC_FINAL;
                    return access;
                }
            }, 0);
            return writer.toByteArray();
        }
    }

    void checkHook(IHook hook, int minimumVersionCode) {
        for (PackageInfo packageInfo : packageInfos) {
            if (packageInfo.versionCode < minimumVersionCode)
                continue;
            try {
                resetState(hook.getClass());
                Helper.packageInfo = new android.content.pm.PackageInfo();
                Helper.packageInfo.versionCode = packageInfo.versionCode;
                Helper.versionCode = packageInfo.versionCode;
                try (InputStream compatibility = new FileInputStream(
                        "src/main/assets/compatibility/compatibility-v1.json")) {
                    CompatibilityRegistry.initialize(
                            compatibility, packageInfo.versionCode, packageInfo.channel);
                }
                Helper.initSharedClasses(packageInfo.classLoader);
                hook.init(packageInfo.classLoader);
            } catch (Throwable e) {
                throw new AssertionError(hook.getName() + ", " + packageInfo.name, e);
            }
        }
    }

    @Test
    public void templateAdViewTest() {
        checkHook(new TemplateAdView(), 29522);
    }

    @Test
    public void launchAdTest() {
        checkHook(new LaunchAd());
    }

    @Test
    public void launchAdFlowResolvesAcrossAuditedHostVersions() throws Exception {
        Method resolver = LaunchAd.class.getDeclaredMethod("resolveFlow", ClassLoader.class);
        resolver.setAccessible(true);
        for (PackageInfo host : packageInfos) {
            String expected = switch (host.channel + ":" + host.versionCode) {
                case "play:29522" -> "d";
                case "domestic:40811" -> "a";
                case "domestic:40408", "domestic:40608", "domestic:40612",
                     "domestic:40816", "domestic:41512", "play:40530", "play:41312" -> "b";
                default -> null;
            };
            if (expected == null) continue;
            Object flow = resolver.invoke(null, host.classLoader);
            assertNotNull(host.name + " must resolve the ad completion path", flow);
            Method complete = flow.getClass().getDeclaredMethod("complete");
            complete.setAccessible(true);
            assertEquals(host.name, expected, ((Method) complete.invoke(flow)).getName());
        }
    }

    @Test
    public void customFilterTest() {
        checkHook(new CustomFilter());
    }

    @Test
    public void feedAdTest() {
        checkHook(new FeedAd());
    }

    @Test
    public void answerListAdTest() {
        checkHook(new AnswerListAd());
    }

    @Test
    public void answerAdTest() {
        checkHook(new AnswerAd());
    }

    @Test
    public void shareAdTest() {
        checkHook(new ShareAd());
    }

    @Test
    public void liveButtonTest() {
        checkHook(new LiveButton());
    }

    @Test
    public void nextAnswerTest() {
        checkHook(new NextAnswer());
    }

    @Test
    public void redDotTest() {
        checkHook(new RedDot());
    }

    @Test
    public void externLinkTest() {
        checkHook(new ExternLink());
    }

    @Test
    public void vipBannerTest() {
        checkHook(new VIPBanner());
    }

    @Test
    public void navButtonTest() {
        checkHook(new NavButton());
    }

    @Test
    public void hotBannerTest() {
        checkHook(new HotBanner());
    }

    @Test
    public void articleTest() {
        checkHook(new Article(), 2615);
    }

    @Test
    public void tagTest() {
        checkHook(new Tag());
    }

    @Test
    public void searchAdTest() {
        checkHook(new SearchAd());
    }

    @Test
    public void cashEntryTest() {
        checkHook(new CashEntry(), 40408);
    }

    @Test
    public void statusBarTest() {
        checkHook(new StatusBar());
    }

    @Test
    public void thirdPartyLoginTest() {
        checkHook(new ThirdPartyLogin());
    }

    @Test
    public void autoRefreshTest() {
        checkHook(new AutoRefresh());
    }

    @Test
    public void autoRefreshResolverTargetsOnlyAutomaticGate() throws Throwable {
        resetState(AutoRefresh.class);
        AutoRefresh hook = new AutoRefresh();
        Method resolver = AutoRefresh.class.getDeclaredMethod("findTryRefreshMethod", Class.class);
        resolver.setAccessible(true);
        assertTrue((boolean) resolver.invoke(hook, TestAutoRefreshManager.class));

        Field targetField = AutoRefresh.class.getDeclaredField("tryRefresh");
        targetField.setAccessible(true);
        Method target = (Method) targetField.get(null);
        assertNotNull(target);
        assertEquals("automaticGate", target.getName());
        assertEquals(4, target.getParameterCount());
        assertEquals(long.class, target.getParameterTypes()[0]);
        assertEquals(int.class, target.getParameterTypes()[1]);
    }

    @Test
    public void autoRefreshKeepsFirstInitialResultAndAllowsManualRefresh() throws Throwable {
        Object fragment = new Object();
        Method markStarted = AutoRefresh.class.getDeclaredMethod(
                "markRefreshStarted", Object.class, boolean.class);
        Method shouldSuppress = AutoRefresh.class.getDeclaredMethod(
                "shouldSuppressRefreshResult", Object.class);
        markStarted.setAccessible(true);
        shouldSuppress.setAccessible(true);

        markStarted.invoke(null, fragment, false);
        assertFalse((boolean) shouldSuppress.invoke(null, fragment));
        assertTrue((boolean) shouldSuppress.invoke(null, fragment));
        assertTrue((boolean) shouldSuppress.invoke(null, fragment));

        markStarted.invoke(null, fragment, true);
        assertFalse((boolean) shouldSuppress.invoke(null, fragment));
    }

    @Test
    public void autoRefreshModernFixturesResolveAllBoundaries() throws Throwable {
        for (PackageInfo packageInfo : packageInfos) {
            if (packageInfo.versionCode < 29522)
                continue;

            resetState(AutoRefresh.class);
            try (InputStream compatibility = new FileInputStream(
                    "src/main/assets/compatibility/compatibility-v1.json")) {
                CompatibilityRegistry.initialize(compatibility, packageInfo.versionCode);
            }
            new AutoRefresh().init(packageInfo.classLoader);

            Field targetField = AutoRefresh.class.getDeclaredField("tryRefresh");
            targetField.setAccessible(true);
            assertNotNull(packageInfo.name + ": automatic refresh gate was not resolved",
                    (Method) targetField.get(null));

            Field boundariesField = AutoRefresh.class.getDeclaredField("reasonRefreshMethods");
            boundariesField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<Method> boundaries = (List<Method>) boundariesField.get(null);
            assertFalse(packageInfo.name + ": refresh reason boundary was not resolved",
                    boundaries.isEmpty());

            Field postResultField = AutoRefresh.class.getDeclaredField("postRefreshSucceed");
            postResultField.setAccessible(true);
            assertNotNull(packageInfo.name + ": refresh result boundary was not resolved",
                    (Method) postResultField.get(null));
        }
    }

    @Test
    public void autoRefresh114TargetsOnlyAutomaticGate() throws Throwable {
        PackageInfo domestic114 = null;
        for (PackageInfo packageInfo : packageInfos) {
            if (packageInfo.versionCode == 40408) {
                domestic114 = packageInfo;
                break;
            }
        }
        assumeTrue("Zhihu 11.4.0 compatibility fixture is not available", domestic114 != null);

        resetState(AutoRefresh.class);
        Helper.packageInfo = new android.content.pm.PackageInfo();
        Helper.packageInfo.versionCode = domestic114.versionCode;
        Helper.versionCode = domestic114.versionCode;
        try (InputStream compatibility = new FileInputStream(
                "src/main/assets/compatibility/compatibility-v1.json")) {
            CompatibilityRegistry.initialize(compatibility, domestic114.versionCode);
        }
        Helper.initSharedClasses(domestic114.classLoader);
        new AutoRefresh().init(domestic114.classLoader);

        Field targetField = AutoRefresh.class.getDeclaredField("tryRefresh");
        targetField.setAccessible(true);
        Method target = (Method) targetField.get(null);
        assertNotNull("Automatic refresh gate was not resolved", target);
        assertEquals("com.zhihu.android.app.feed.util.FeedAutoRefreshManager",
                target.getDeclaringClass().getName());
        assertEquals(void.class, target.getReturnType());
        assertEquals(4, target.getParameterCount());
        assertEquals(long.class, target.getParameterTypes()[0]);
        assertEquals(int.class, target.getParameterTypes()[1]);

        Field reasonRefreshField = AutoRefresh.class.getDeclaredField("reasonRefresh");
        reasonRefreshField.setAccessible(true);
        Method reasonRefresh = (Method) reasonRefreshField.get(null);
        assertNotNull("Refresh reason boundary was not resolved", reasonRefresh);
        assertEquals(boolean.class, reasonRefresh.getParameterTypes()[0]);
        assertEquals("com.zhihu.android.feed.delegate.m",
                reasonRefresh.getParameterTypes()[1].getName());

        Field postResultField = AutoRefresh.class.getDeclaredField("postRefreshSucceed");
        postResultField.setAccessible(true);
        Method postResult = (Method) postResultField.get(null);
        assertNotNull("Refresh result boundary was not resolved", postResult);
        assertEquals("postRefreshSucceed", postResult.getName());
    }

    @Test
    public void autoRefreshPlay1095ResolvesConfiguredBoundaries() throws Throwable {
        PackageInfo play1095 = null;
        for (PackageInfo packageInfo : packageInfos) {
            if (packageInfo.versionCode == 29522) {
                play1095 = packageInfo;
                break;
            }
        }
        assumeTrue("Zhihu Play 10.95.0 compatibility fixture is not available", play1095 != null);

        resetState(AutoRefresh.class);
        try (InputStream compatibility = new FileInputStream(
                "src/main/assets/compatibility/compatibility-v1.json")) {
            CompatibilityRegistry.initialize(compatibility, play1095.versionCode);
        }
        new AutoRefresh().init(play1095.classLoader);

        Field targetField = AutoRefresh.class.getDeclaredField("tryRefresh");
        targetField.setAccessible(true);
        Method target = (Method) targetField.get(null);
        assertNotNull("Play automatic refresh gate was not resolved", target);
        assertEquals("com.zhihu.android.app.feed.util.FeedAutoRefreshManager",
                target.getDeclaringClass().getName());

        Field boundariesField = AutoRefresh.class.getDeclaredField("reasonRefreshMethods");
        boundariesField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Method> boundaries = (List<Method>) boundariesField.get(null);
        assertEquals("Play wrapper and implementation boundaries must both be hooked",
                2, boundaries.size());
        for (Method boundary : boundaries) {
            assertEquals(boolean.class, boundary.getParameterTypes()[0]);
            assertEquals("g40.k", boundary.getParameterTypes()[1].getName());
        }

        Field postResultField = AutoRefresh.class.getDeclaredField("postRefreshSucceed");
        postResultField.setAccessible(true);
        assertNotNull("Play refresh result boundary was not resolved",
                (Method) postResultField.get(null));
    }

    @Test
    public void navResTest() {
        checkHook(new NavRes());
    }

    @Test
    public void feedTopHotBannerTest() {
        checkHook(new FeedTopHotBanner());
    }

    @Test
    public void headZoneBannerTest() {
        checkHook(new HeadZoneBanner());
    }

    @Test
    public void mineHybridViewTest() {
        checkHook(new MineHybridView());
    }

    @Test
    public void followButtonTest() {
        checkHook(new FollowButton());
    }

    @Test
    public void followDiscoverFriendTest() {
        checkHook(new FollowDiscoverFriend(), 41910);
    }

    @Test
    public void topAudioButtonTest() {
        checkHook(new TopAudioButton(), 41910);
    }

    @Test
    public void topActivityTabTest() {
        checkHook(new TopActivityTab(), 41910);
    }

    @Test
    public void fullScreen() {
        checkHook(new FullScreen());
    }

    public static ClassLoader requireDomestic1119() {
        for (PackageInfo packageInfo : packageInfos) {
            if (packageInfo.versionCode == 41910 && "domestic".equals(packageInfo.channel)) {
                return packageInfo.classLoader;
            }
        }
        throw new org.junit.AssumptionViolatedException("Zhihu 11.19.0 (41910) fixture not available");
    }

    @Test
    public void domestic1119NewBlockTargetsResolve() throws Throwable {
        ClassLoader cl = requireDomestic1119();
        Helper.versionCode = 41910;
        Helper.initSharedClasses(cl);

        resetState(VIPBanner.class);
        new VIPBanner().init(cl);
        Field vipProfileField = VIPBanner.class.getDeclaredField("VipProfileImpl");
        vipProfileField.setAccessible(true);
        assertNotNull("VipProfileImpl must resolve on 11.19.0", vipProfileField.get(null));
        Field renderDataField = VIPBanner.class.getDeclaredField("ProfileServiceAreaRenderData");
        renderDataField.setAccessible(true);
        assertNotNull("ProfileServiceAreaRenderData must resolve on 11.19.0", renderDataField.get(null));
        Field widgetTitleField = VIPBanner.class.getDeclaredField("profileWidgetTitle");
        widgetTitleField.setAccessible(true);
        assertNotNull("ProfileWidget.title must resolve on 11.19.0", widgetTitleField.get(null));

        Method shouldHide = VIPBanner.class.getDeclaredMethod("shouldHideProfileWidgetTitle", String.class);
        shouldHide.setAccessible(true);
        assertTrue((boolean) shouldHide.invoke(null, "知乎社交星系"));
        assertTrue((boolean) shouldHide.invoke(null, "圈子广场"));
        assertFalse((boolean) shouldHide.invoke(null, "最近浏览"));
        assertFalse((boolean) shouldHide.invoke(null, "我的书架"));

        resetState(HeadZoneBanner.class);
        new HeadZoneBanner().init(cl);
        Field hotTopicMethod = HeadZoneBanner.class.getDeclaredField("hotTopicGetDisplayTopics");
        hotTopicMethod.setAccessible(true);
        assertNotNull("HotTopic.getDisplayTopics must resolve on 11.19.0", hotTopicMethod.get(null));
        Field billboardEntryField = HeadZoneBanner.class.getDeclaredField("billboardEntryListClass");
        billboardEntryField.setAccessible(true);
        assertNotNull("BillboardEntryList must resolve on 11.19.0", billboardEntryField.get(null));
        Field billboardLanternField = HeadZoneBanner.class.getDeclaredField("billboardLanternListClass");
        billboardLanternField.setAccessible(true);
        assertNotNull("BillboardLanternList must resolve on 11.19.0", billboardLanternField.get(null));
        Field billbordActivityField = HeadZoneBanner.class.getDeclaredField("billbordActivityVH");
        billbordActivityField.setAccessible(true);
        assertNotNull("BillbordActivityVH must resolve on 11.19.0", billbordActivityField.get(null));
        Field hotHeadLineField = HeadZoneBanner.class.getDeclaredField("hotHeadLineHolder");
        hotHeadLineField.setAccessible(true);
        assertNotNull("HotHeadLineHolder must resolve on 11.19.0", hotHeadLineField.get(null));
        Field rankHotEventField = HeadZoneBanner.class.getDeclaredField("rankFeedContentHotEvent");
        rankHotEventField.setAccessible(true);
        assertNotNull("RankFeedContent.hotEvent must resolve on 11.19.0", rankHotEventField.get(null));
        Field rankVoteAreaField = HeadZoneBanner.class.getDeclaredField("rankFeedContentVoteArea");
        rankVoteAreaField.setAccessible(true);
        assertNotNull("RankFeedContent.voteArea must resolve on 11.19.0", rankVoteAreaField.get(null));
        Field rankHolderField = HeadZoneBanner.class.getDeclaredField("rankFeedViewTotalHolderNew");
        rankHolderField.setAccessible(true);
        assertNotNull("RankFeedViewTotalHolderNew must resolve on 11.19.0", rankHolderField.get(null));
        Field hotHeadHolderField = HeadZoneBanner.class.getDeclaredField("hotListHeadHolder");
        hotHeadHolderField.setAccessible(true);
        assertNotNull("HotListHeadHolder must resolve on 11.19.0", hotHeadHolderField.get(null));

        resetState(HotBanner.class);
        new HotBanner().init(cl);
        Field floatMgrField = HotBanner.class.getDeclaredField("FloatNotificationManager");
        floatMgrField.setAccessible(true);
        assertNotNull("FloatNotificationManager must resolve on 11.19.0", floatMgrField.get(null));
        Field absNotifField = HotBanner.class.getDeclaredField("AbstractNotificationView");
        absNotifField.setAccessible(true);
        assertNotNull("AbstractNotificationView must resolve on 11.19.0", absNotifField.get(null));
        Field floatLeftField = HotBanner.class.getDeclaredField("FloatNotificationViewTextLeft");
        floatLeftField.setAccessible(true);
        assertNotNull("FloatNotificationViewTextLeft must resolve on 11.19.0", floatLeftField.get(null));
        Field floatRightField = HotBanner.class.getDeclaredField("FloatNotificationViewTextRight");
        floatRightField.setAccessible(true);
        assertNotNull("FloatNotificationViewTextRight must resolve on 11.19.0", floatRightField.get(null));
        Method collectBind = HotBanner.class.getDeclaredMethod("collectNotificationBindMethods");
        collectBind.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Method> notifBindMethods = (List<Method>) collectBind.invoke(null);
        assertTrue("Concrete float notification bind methods must resolve on 11.19.0", notifBindMethods.size() >= 2);
        for (Method bm : notifBindMethods) {
            assertFalse("Hooked notification method must not be abstract: " + bm, Modifier.isAbstract(bm.getModifiers()));
            assertFalse("Hooked notification method must not be native: " + bm, Modifier.isNative(bm.getModifiers()));
        }
        for (String fName : new String[]{
                "CrossPanelLifeCircle",
                "PanelBubbleView",
                "PanelBubbleViewNew",
                "GrowthReadingCardView",
                "BottomNotificationView"
        }) {
            Field f = HotBanner.class.getDeclaredField(fName);
            f.setAccessible(true);
            assertNotNull(fName + " must resolve on 11.19.0", f.get(null));
        }
        Method collectExtra = HotBanner.class.getDeclaredMethod("collectExtraBottomFloatMethods");
        collectExtra.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Method> extraFloatMethods = (List<Method>) collectExtra.invoke(null);
        assertTrue("Extra bottom float methods (plus bubble / reading card / bottom push / user guide) must resolve on 11.19.0",
                extraFloatMethods.size() >= 6);
        for (Method em : extraFloatMethods) {
            assertFalse("Hooked bottom float method must not be abstract: " + em, Modifier.isAbstract(em.getModifiers()));
            assertFalse("Hooked bottom float method must not be native: " + em, Modifier.isNative(em.getModifiers()));
        }
        Field userGuideField = HotBanner.class.getDeclaredField("UserGuideDelegate");
        userGuideField.setAccessible(true);
        assertNotNull("UserGuideDelegate must resolve on 11.19.0", userGuideField.get(null));
        Field pushGuideField = HotBanner.class.getDeclaredField("PushGuideDialogInterfaceImpl");
        pushGuideField.setAccessible(true);
        assertNotNull("PushGuideDialogInterfaceImpl must resolve on 11.19.0", pushGuideField.get(null));
        Field feedOpenPushField = HotBanner.class.getDeclaredField("FeedGuideOpenPushDialog");
        feedOpenPushField.setAccessible(true);
        assertNotNull("FeedGuideOpenPushDialog must resolve on 11.19.0", feedOpenPushField.get(null));

        resetState(CommentAd.class);
        new CommentAd().init(cl);
        Field atmCfgMethod = CommentAd.class.getDeclaredField("getAtmosphereConfig");
        atmCfgMethod.setAccessible(true);
        assertNotNull("Comment atmosphere config getter must resolve on 11.19.0", atmCfgMethod.get(null));
        Field atmSetMethod = CommentAd.class.getDeclaredField("setAtmosphereConfig");
        atmSetMethod.setAccessible(true);
        assertNotNull("Comment atmosphere config setter must resolve on 11.19.0", atmSetMethod.get(null));
        Field atmHelperCls = CommentAd.class.getDeclaredField("AtmosphereUIHelper");
        atmHelperCls.setAccessible(true);
        assertNotNull("AtmosphereUIHelper must resolve on 11.19.0", atmHelperCls.get(null));
        Field atmHelperMethods = CommentAd.class.getDeclaredField("atmosphereHelperMethods");
        atmHelperMethods.setAccessible(true);
        assertTrue("AtmosphereUIHelper response methods must resolve on 11.19.0",
                ((List<?>) atmHelperMethods.get(null)).size() >= 2);
        Field atmBindMethod = CommentAd.class.getDeclaredField("atmosphereHolderBindMethod");
        atmBindMethod.setAccessible(true);
        assertNotNull("AtmosphereHolder typed bind method must resolve on 11.19.0", atmBindMethod.get(null));
        for (String rnField : new String[]{
                "RnResponseUtilClass",
                "rnResponseHeadersMethod",
                "rnDataReceivedMethod",
                "rnIncrementalDataMethod",
                "rnCompleteMethod"
        }) {
            Field f = CommentAd.class.getDeclaredField(rnField);
            f.setAccessible(true);
            assertNotNull("CommentAd." + rnField + " must resolve on 11.19.0", f.get(null));
        }

        Class<?> rnSanitizer = Class.forName("com.shatyuka.zhiliao.hooks.RnResponseSanitizer");
        for (String sanField : new String[]{
                "RnNetworkingCallbackClass",
                "rnCallbackOnResponseMethod",
                "okResponseCodeMethod",
                "okResponseRequestMethod",
                "okRequestUrlMethod",
                "okResponseHeaderMethod",
                "okResponseBodyMethod",
                "okResponseNewBuilderMethod",
                "okResponseBodyContentTypeMethod",
                "okResponseBodyBytesMethod",
                "okResponseBodyCreateBytesMethod",
                "okResponseBuilderRemoveHeaderMethod",
                "okResponseBuilderBodyMethod",
                "okResponseBuilderBuildMethod"
        }) {
            Field f = rnSanitizer.getDeclaredField(sanField);
            f.setAccessible(true);
            assertNotNull("RnResponseSanitizer." + sanField + " must resolve on 11.19.0", f.get(null));
        }

        // Verify SearchPurify (AI search compact box + floating voice ask + result follow-up voice bar + activity pendant)
        resetState(SearchPurify.class);
        new SearchPurify().init(cl);
        for (String spField : new String[]{
                "SearchWidgetHolder2",
                "holderContainerField",
                "holderCompactStateField",
                "holderRefreshMethod",
                "holderApplyCompactMethod",
                "holderSetSwitchSilentlyMethod",
                "holderUpdateAiStateMethod",
                "holderEnableCompactFlagMethod",
                "holderPublicRefreshMethod",
                "SearchExperimentClass",
                "experimentKanshanUiMethod",
                "experimentVoiceSearchMethod",
                "SearchVoiceHelperClass",
                "SearchVoiceEmbedPanelView",
                "SearchAudioPanelView",
                "FollowUpBarController",
                "FollowUpSearchBarView",
                "RnBaseViewManagerClass",
                "rnSetTestIdMethod"
        }) {
            Field f = SearchPurify.class.getDeclaredField(spField);
            f.setAccessible(true);
            assertNotNull("SearchPurify." + spField + " must resolve on 11.19.0", f.get(null));
        }
        Field voiceAttachField = SearchPurify.class.getDeclaredField("voiceAttachMethods");
        voiceAttachField.setAccessible(true);
        assertTrue("SearchPurify.voiceAttachMethods must resolve a/b on 11.19.0",
                ((List<?>) voiceAttachField.get(null)).size() >= 2);
        Field followUpCtrlField = SearchPurify.class.getDeclaredField("followUpControllerMethods");
        followUpCtrlField.setAccessible(true);
        assertTrue("SearchPurify.followUpControllerMethods must resolve on 11.19.0",
                ((List<?>) followUpCtrlField.get(null)).size() >= 2);

        // Verify AppUpdateBlock (automatic update/beta popups + silent APK downloads)
        resetState(AppUpdateBlock.class);
        new AppUpdateBlock().init(cl);
        for (String upField : new String[]{
                "UpdateManagerClass",
                "PackageInfoClass",
                "checkUpdateMethod",
                "handlePackageInfoMethod",
                "routeUpgradeDialogMethod",
                "silentDownloadMethod",
                "zhongCeActionMethod",
                "showForceDialogMethod",
                "showZhongCeDialogMethod",
                "checkSsoInternalMethod",
                "showZhongCeH5Method",
                "UpgradeDialogFragmentClass",
                "upgradeDialogGetArgsMethod",
                "upgradeDialogPopSelfMethod",
                "ZhongCeSimpleDialogClass",
                "ForceUpdateDialogClass"
        }) {
            Field f = AppUpdateBlock.class.getDeclaredField(upField);
            f.setAccessible(true);
            assertNotNull("AppUpdateBlock." + upField + " must resolve on 11.19.0", f.get(null));
        }

        resetState(TopActivityTab.class);
        new TopActivityTab().init(cl);
        Field topTabsField = TopActivityTab.class.getDeclaredField("TopTabs");
        topTabsField.setAccessible(true);
        assertNotNull("TopTabs must resolve on 11.19.0", topTabsField.get(null));
        Field topTabsDeserField = TopActivityTab.class.getDeclaredField("TopTabsDeserializer");
        topTabsDeserField.setAccessible(true);
        assertNotNull("TopTabsAutoJacksonDeserializer must resolve on 11.19.0", topTabsDeserField.get(null));
        Field topTabRepoField = TopActivityTab.class.getDeclaredField("TopTabRepo");
        topTabRepoField.setAccessible(true);
        assertNotNull("TopTabRepo must resolve on 11.19.0", topTabRepoField.get(null));

        Class<?> topTabsCls = cl.loadClass("com.zhihu.android.api.model.TopTabs");
        Class<?> topTabInfoCls = cl.loadClass("com.zhihu.android.api.model.TopTabInfo");
        Object topTabsObj = topTabsCls.getConstructor().newInstance();
        Object actTab = topTabInfoCls.getConstructor().newInstance();
        topTabInfoCls.getMethod("setTabType", String.class).invoke(actTab, "activity");
        topTabInfoCls.getMethod("setTabName", String.class).invoke(actTab, "年度趋势报告");
        Object followTab = topTabInfoCls.getConstructor().newInstance();
        topTabInfoCls.getMethod("setTabType", String.class).invoke(followTab, "follow");
        topTabInfoCls.getMethod("setTabName", String.class).invoke(followTab, "关注");
        Object recTab = topTabInfoCls.getConstructor().newInstance();
        topTabInfoCls.getMethod("setTabType", String.class).invoke(recTab, "recommend");
        topTabInfoCls.getMethod("setTabName", String.class).invoke(recTab, "推荐");
        Object hotTab = topTabInfoCls.getConstructor().newInstance();
        topTabInfoCls.getMethod("setTabType", String.class).invoke(hotTab, "hot");
        topTabInfoCls.getMethod("setTabName", String.class).invoke(hotTab, "热榜");
        Object extraActTab = topTabInfoCls.getConstructor().newInstance();
        topTabInfoCls.getMethod("setTabType", String.class).invoke(extraActTab, "normal");
        topTabInfoCls.getMethod("setActivityTabId", String.class).invoke(extraActTab, "act_2026");
        Object userChannelTab = topTabInfoCls.getConstructor().newInstance();
        topTabInfoCls.getMethod("setTabType", String.class).invoke(userChannelTab, "normal");
        topTabInfoCls.getMethod("setTabName", String.class).invoke(userChannelTab, "数码");

        topTabsCls.getMethod("setTopActivity", topTabInfoCls).invoke(topTabsObj, actTab);
        topTabsCls.getMethod("setTabs", List.class).invoke(topTabsObj,
                new java.util.ArrayList<>(java.util.Arrays.asList(followTab, recTab, hotTab, actTab, extraActTab, userChannelTab)));

        Method sanitizeTopTabs = TopActivityTab.class.getDeclaredMethod("sanitizeTopTabs", Object.class);
        sanitizeTopTabs.setAccessible(true);
        sanitizeTopTabs.invoke(null, topTabsObj);
        assertEquals("topActivity promotional tab must be cleared",
                null, topTabsCls.getMethod("getTopActivity").invoke(topTabsObj));
        List<?> keptTabs = (List<?>) topTabsCls.getMethod("getTabs").invoke(topTabsObj);
        assertEquals("Core tabs and user channel must remain while activity tabs are stripped", 4, keptTabs.size());
        assertEquals(followTab, keptTabs.get(0));
        assertEquals(recTab, keptTabs.get(1));
        assertEquals(hotTab, keptTabs.get(2));
        assertEquals(userChannelTab, keptTabs.get(3));

        resetState(FeedAd.class);
        new FeedAd().init(cl);
        Field focusDeserField = FeedAd.class.getDeclaredField("AdFocusDataDeserializer");
        focusDeserField.setAccessible(true);
        assertNotNull("AdFocusDataAutoJacksonDeserializer must resolve on 11.19.0", focusDeserField.get(null));
        Field focusViewField = FeedAd.class.getDeclaredField("AdFocusView");
        focusViewField.setAccessible(true);
        assertNotNull("AdFocusView must resolve on 11.19.0", focusViewField.get(null));
        Field sduiCardField = FeedAd.class.getDeclaredField("SDUICard");
        sduiCardField.setAccessible(true);
        assertNotNull("SDUICard must resolve on 11.19.0", sduiCardField.get(null));
        Field sduiFeedbackField = FeedAd.class.getDeclaredField("sduiFeedbackActionType");
        sduiFeedbackField.setAccessible(true);
        assertNotNull("SDUI Action.Type.Feedback must resolve on 11.19.0", sduiFeedbackField.get(null));

        // Behavioral verification on real 11.19.0 SDUI Card/Line/Action models
        Class<?> cardCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.Card");
        Class<?> lineCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.Line");
        Class<?> textCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.TextElement");
        Class<?> imgCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.ImageElement");
        Class<?> viewCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.ViewElement");
        Class<?> actionCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.Action");
        Class<?> actionTypeCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.Action$Type");

        Object titleEl = textCls.getConstructor().newInstance();
        textCls.getMethod("setText", String.class).invoke(titleEl, "如何评价新模型");
        Object bodyEl = textCls.getConstructor().newInstance();
        textCls.getMethod("setText", String.class).invoke(bodyEl, "正文摘要内容");

        Object voteEl = textCls.getConstructor().newInstance();
        textCls.getMethod("setText", String.class).invoke(voteEl, "165");
        Object closeImg = imgCls.getConstructor().newInstance();
        Object feedbackAction = actionCls.getConstructor().newInstance();
        actionCls.getMethod("setType", actionTypeCls).invoke(feedbackAction, actionTypeCls.getField("Feedback").get(null));
        imgCls.getMethod("setAction", actionCls).invoke(closeImg, feedbackAction);
        Object closeWrap = lineCls.getConstructor().newInstance();
        lineCls.getMethod("setElements", List.class).invoke(closeWrap, new java.util.ArrayList<>(java.util.Collections.singletonList(closeImg)));

        Object actionRow = lineCls.getConstructor().newInstance();
        lineCls.getMethod("setElements", List.class).invoke(actionRow, new java.util.ArrayList<>(java.util.Arrays.asList(voteEl, closeWrap)));

        Object spacer = viewCls.getConstructor().newInstance();
        Object hotText = textCls.getConstructor().newInstance();
        textCls.getMethod("setText", String.class).invoke(hotText, "家长群接龙驱逐9岁骨折... 991 万人正在热议");
        Object hotRow = lineCls.getConstructor().newInstance();
        lineCls.getMethod("setElements", List.class).invoke(hotRow, new java.util.ArrayList<>(java.util.Collections.singletonList(hotText)));

        Object card = cardCls.getConstructor().newInstance();
        cardCls.getMethod("setElements", List.class).invoke(card, new java.util.ArrayList<>(java.util.Arrays.asList(titleEl, bodyEl, actionRow, spacer, hotRow)));

        Method sanitize = FeedAd.class.getDeclaredMethod("sanitizeSduiCard", Object.class, boolean.class, boolean.class);
        sanitize.setAccessible(true);

        // Toggle isolation: hide only hot discussion pill, keep close button
        sanitize.invoke(null, card, false, true);
        List<?> afterDiscussOnly = (List<?>) cardCls.getMethod("getElements").invoke(card);
        assertEquals("Hot discussion pill and preceding spacer must be removed while keeping title/body/actions", 3, afterDiscussOnly.size());
        List<?> actionRowKeepClose = (List<?>) lineCls.getMethod("getElements").invoke(actionRow);
        assertEquals("Close button must stay when hideCloseBtn is false", 2, actionRowKeepClose.size());

        // Now hide close button as well
        sanitize.invoke(null, card, true, false);
        List<?> afterActionRow = (List<?>) lineCls.getMethod("getElements").invoke(actionRow);
        assertEquals("Bottom-right Feedback X button wrapper must be removed while keeping vote button", 1, afterActionRow.size());
        assertEquals(voteEl, afterActionRow.get(0));

        // Verify mixed tailElement (label + Feedback X) strips Feedback X while keeping label
        Object mixedTailLabel = textCls.getConstructor().newInstance();
        textCls.getMethod("setText", String.class).invoke(mixedTailLabel, "500+感兴趣");
        Object mixedTailX = imgCls.getConstructor().newInstance();
        imgCls.getMethod("setAction", actionCls).invoke(mixedTailX, feedbackAction);
        Object mixedTailLine = lineCls.getConstructor().newInstance();
        lineCls.getMethod("setElements", List.class).invoke(mixedTailLine, new java.util.ArrayList<>(java.util.Arrays.asList(mixedTailLabel, mixedTailX)));
        lineCls.getMethod("setTailElement", cl.loadClass("com.zhihu.android.ui.shared.sdui.model.Element")).invoke(actionRow, mixedTailLine);
        sanitize.invoke(null, card, true, false);
        List<?> tailRemaining = (List<?>) lineCls.getMethod("getElements").invoke(mixedTailLine);
        assertEquals("Feedback X inside composite tailElement must be stripped while retaining sibling label", 1, tailRemaining.size());
        assertEquals(mixedTailLabel, tailRemaining.get(0));

        // Verify Zhi+ commercial soft-ad field resolution & accurate discrimination on real 11.19.0 Card / ApiTemplateRoot
        resetState(CustomFilter.class);
        new CustomFilter().init(cl);
        Field cardPromoField = CustomFilter.class.getDeclaredField("Card_Extra_promotion");
        cardPromoField.setAccessible(true);
        assertNotNull("Card$Extra.promotion must resolve on 11.19.0", cardPromoField.get(null));
        Field tmplPromoField = CustomFilter.class.getDeclaredField("ApiTemplateRoot_promotionExtra");
        tmplPromoField.setAccessible(true);
        assertNotNull("ApiTemplateRoot.promotionExtra must resolve on 11.19.0", tmplPromoField.get(null));
        Field tmplBrandPromoField = CustomFilter.class.getDeclaredField("ApiTemplateRoot_brandPromotionExtra");
        tmplBrandPromoField.setAccessible(true);
        assertNotNull("ApiTemplateRoot.brandPromotionExtra must resolve on 11.19.0", tmplBrandPromoField.get(null));

        Method isPromo = CustomFilter.class.getDeclaredMethod("isCommercialPromotion", String.class);
        isPromo.setAccessible(true);
        assertTrue((boolean) isPromo.invoke(null, "{\"is_card\":true,\"id\":\"f3af35e1\",\"topstory_info\":\"bid=64.4&pctr=0.0425&price=0\",\"parameters\":\"plugcb=https%3A%2F%2Fsugar.zhihu.com%2Fplutus_adreaper_callback%3Fcid%3D1\"}"));
        assertTrue((boolean) isPromo.invoke(null, "{\"sign\":\"abc123\",\"impression_tracks\":[\"https://sugar.zhihu.com/ad-track/zplus_log\"]}"));
        assertFalse((boolean) isPromo.invoke(null, (Object) null));
        assertFalse((boolean) isPromo.invoke(null, ""));
        assertFalse((boolean) isPromo.invoke(null, "{}"));
        assertFalse((boolean) isPromo.invoke(null, "{\"sign\":\"\",\"note\":\"ordinary\"}"));

        Class<?> extraCls = cl.loadClass("com.zhihu.android.ui.shared.sdui.model.Card$Extra");
        Object commercialCard = cardCls.getConstructor().newInstance();
        Object commercialExtra = extraCls.getConstructor().newInstance();
        extraCls.getMethod("setContentType", String.class).invoke(commercialExtra, "article");
        extraCls.getMethod("setPromotion", String.class).invoke(commercialExtra, "{\"is_card\":true,\"topstory_info\":\"bid=65&pctr=0.039\",\"parameters\":\"plugcb=plutus_adreaper_callback\"}");
        cardCls.getMethod("setExtra", extraCls).invoke(commercialCard, commercialExtra);

        Object normalArticleCard = cardCls.getConstructor().newInstance();
        Object normalExtra = extraCls.getConstructor().newInstance();
        extraCls.getMethod("setContentType", String.class).invoke(normalExtra, "article");
        cardCls.getMethod("setExtra", extraCls).invoke(normalArticleCard, normalExtra);

        Method isCommercialCard = CustomFilter.class.getDeclaredMethod("isCommercialSduiCard", Object.class);
        isCommercialCard.setAccessible(true);
        assertTrue("Commercial Zhi+ article card must be flagged", (boolean) isCommercialCard.invoke(null, commercialCard));
        assertFalse("Normal organic article card must NOT be flagged", (boolean) isCommercialCard.invoke(null, normalArticleCard));

        Field tmplRootPromo = FeedAd.class.getDeclaredField("TemplateRoot_promotionExtra");
        tmplRootPromo.setAccessible(true);
        assertNotNull("TemplateRoot.promotionExtra must resolve on 11.19.0", tmplRootPromo.get(null));
        Field rankPromo = FeedAd.class.getDeclaredField("RankFeed_promotionExtra");
        rankPromo.setAccessible(true);
        assertNotNull("RankFeed.promotionExtra must resolve on 11.19.0", rankPromo.get(null));
    }

    @Test
    public void commentAdStripsRnAtmosphereFieldSafelyWithoutCorruptingCommentText() throws Throwable {
        Method strip = CommentAd.class.getDeclaredMethod("stripJsonFieldToNull", String.class, String.class);
        strip.setAccessible(true);
        Method isCommentUrl = CommentAd.class.getDeclaredMethod("isCommentResponseUrl", String.class);
        isCommentUrl.setAccessible(true);

        assertTrue((boolean) isCommentUrl.invoke(null, "https://api.zhihu.com/comment_v5/answers/123/root_comment?order_by=score&limit=20"));
        assertTrue((boolean) isCommentUrl.invoke(null, "https://api.zhihu.com/comment_v5/comment/456/child_comments?limit=20"));
        assertFalse((boolean) isCommentUrl.invoke(null, "https://api.zhihu.com/topstory/recommend"));

        String sample = "{\"paging\":{\"is_end\":false},"
                + "\"data\":[{\"content\":\"讨论一下 \\\"atmosphere_voting_config\\\":{\\\"a\\\":1} 这个字段\"}],"
                + "\"atmosphere_voting_config\":{\"daily_frequency\":1,\"title\":\"你对该内容下的评论氛围是否满意？\","
                + "\"detail\":[{\"title\":\"不满\",\"note\":\"a\\\"b}c\"},{\"title\":\"满意\"}]},"
                + "\"common_counts\":99}";
        String cleaned = (String) strip.invoke(null, sample, "atmosphere_voting_config");
        assertTrue("Real atmosphere_voting_config object must be replaced with null",
                cleaned.contains("\"atmosphere_voting_config\":null,\"common_counts\":99"));
        assertTrue("Comment text mentioning atmosphere_voting_config must stay untouched",
                cleaned.contains("讨论一下 \\\"atmosphere_voting_config\\\":{\\\"a\\\":1} 这个字段"));
        // Resulting JSON must remain valid JSON
        org.json.JSONObject parsed = new org.json.JSONObject(cleaned);
        assertTrue("Parsed atmosphere_voting_config must be JSONObject.NULL", parsed.isNull("atmosphere_voting_config"));
        assertEquals(99, parsed.getInt("common_counts"));

        // Already null or unrelated JSON returns same reference without reallocation
        String alreadyNull = "{\"atmosphere_voting_config\":null,\"common_counts\":1}";
        assertEquals(alreadyNull, strip.invoke(null, alreadyNull, "atmosphere_voting_config"));
        String truncated = "{\"atmosphere_voting_config\":{\"daily_frequency\":1";
        assertEquals(truncated, strip.invoke(null, truncated, "atmosphere_voting_config"));
    }

    @Test
    public void searchPurifyStripsPendantWithoutTouchingAvatarPendantOrResultText() throws Throwable {
        Class<?> rnSanitizer = Class.forName("com.shatyuka.zhiliao.hooks.RnResponseSanitizer");
        Method strip = rnSanitizer.getDeclaredMethod("stripJsonFieldToNull", String.class, String.class);
        strip.setAccessible(true);
        Method isSearchUrl = SearchPurify.class.getDeclaredMethod("isSearchResponseUrl", String.class);
        isSearchUrl.setAccessible(true);

        assertTrue((boolean) isSearchUrl.invoke(null, "https://api.zhihu.com/search_v3?t=general&q=%E5%92%96%E5%95%A1"));
        assertTrue((boolean) isSearchUrl.invoke(null, "https://www.zhihu.com/api/v4/search/general?q=test"));
        assertFalse((boolean) isSearchUrl.invoke(null, "https://api.zhihu.com/topstory/recommend"));

        String searchJson = "{\"paging\":{\"is_end\":false},"
                + "\"data\":[{\"author\":{\"name\":\"咖啡师\",\"avatar_pendant\":\"https://pic.zhimg.com/frame.png\"},"
                + "\"excerpt\":\"文中提到 \\\"pendant\\\":{\\\"id\\\":1} 挂件\"}],"
                + "\"pendant\":{\"id\":\"card_draw_2026\",\"image\":\"https://pic.zhimg.com/draw.png\",\"url\":\"zhihu://promo\"}}";
        String cleaned = (String) strip.invoke(null, searchJson, "pendant");
        org.json.JSONObject parsed = new org.json.JSONObject(cleaned);
        assertTrue("Top-level pendant must be nullified", parsed.isNull("pendant"));
        assertEquals("Author avatar_pendant must remain intact",
                "https://pic.zhimg.com/frame.png",
                parsed.getJSONArray("data").getJSONObject(0).getJSONObject("author").getString("avatar_pendant"));
        assertTrue("Excerpt mentioning pendant must stay untouched",
                parsed.getJSONArray("data").getJSONObject(0).getString("excerpt").contains("\"pendant\""));

        // Gzip helper round-trip
        java.io.ByteArrayOutputStream rawOut = new java.io.ByteArrayOutputStream();
        try (java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(rawOut)) {
            gz.write(searchJson.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        byte[] gzBytes = rawOut.toByteArray();
        Method isGzip = rnSanitizer.getDeclaredMethod("isGzipBytes", byte[].class);
        isGzip.setAccessible(true);
        Method gunzip = rnSanitizer.getDeclaredMethod("gunzip", byte[].class);
        gunzip.setAccessible(true);
        assertTrue((boolean) isGzip.invoke(null, (Object) gzBytes));
        byte[] unzipped = (byte[]) gunzip.invoke(null, (Object) gzBytes);
        assertEquals(searchJson, new String(unzipped, java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    public void appUpdateBlockDistinguishesManualFromAutomaticChecks() throws Throwable {
        Method isFromUser = AppUpdateBlock.class.getDeclaredMethod("isFromUserArgument", Object.class);
        isFromUser.setAccessible(true);
        assertTrue((boolean) isFromUser.invoke(null, Boolean.TRUE));
        assertTrue((boolean) isFromUser.invoke(null, "true"));
        assertTrue((boolean) isFromUser.invoke(null, "TRUE"));
        assertFalse((boolean) isFromUser.invoke(null, Boolean.FALSE));
        assertFalse((boolean) isFromUser.invoke(null, "false"));
        assertFalse((boolean) isFromUser.invoke(null, (Object) null));
    }
}
