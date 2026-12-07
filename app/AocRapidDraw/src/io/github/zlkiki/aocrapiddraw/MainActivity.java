package io.github.zlkiki.aocrapiddraw;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * E-Ink refined MVP control console with high-contrast cards, active state chips,
 * monochrome app icons, and quick per-app region/clear tuning.
 */
public class MainActivity extends Activity {
    public static volatile boolean sVisible = false;

    private AppProfileStore mStore;
    private TextView mHeaderBadge;
    private TextView mStatusView;
    private TextView mPermSummaryView;
    private LinearLayout mPermCard;
    private Button mBtnOverlayPerm;
    private Button mBtnA11yPerm;

    private LinearLayout mAppsContainer;
    private LinearLayout mEditorContainer;
    private Button mBtnManualToggle;

    private String mSelectedPkg;
    private int mScreenW = 1404;
    private int mScreenH = 1872;
    private final ColorMatrixColorFilter mGrayFilter = createGrayFilter();

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mTick = new Runnable() {
        @Override public void run() {
            refreshStatusOnly();
            mHandler.postDelayed(this, 800);
        }
    };

    private static ColorMatrixColorFilter createGrayFilter() {
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0f);
        return new ColorMatrixColorFilter(cm);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mStore = new AppProfileStore(this);
        mSelectedPkg = mStore.getLastTargetPackage();

        Point sz = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(sz);
        mScreenW = sz.x;
        mScreenH = sz.y;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.WHITE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = UiStyle.dp(this, 18);
        root.setPadding(pad, UiStyle.dp(this, 14), pad, pad);
        scroll.addView(root);

        // Top Header Bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiStyle.dp(this, 10));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                UiStyle.dp(this, 42), UiStyle.dp(this, 42));
        llp.setMargins(0, 0, UiStyle.dp(this, 12), 0);
        logo.setLayoutParams(llp);
        header.addView(logo);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = new TextView(this);
        title.setText("AOC RapidDraw");
        title.setTextColor(UiStyle.INK_BLACK);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        TextView sub = new TextView(this);
        sub.setText("외부 필기 앱 초저지연 OSD 어시스트 · v0.2");
        sub.setTextColor(UiStyle.INK_MUTED);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleCol.addView(title);
        titleCol.addView(sub);
        header.addView(titleCol);

        mHeaderBadge = UiStyle.makeBadge(this, "대기", false);
        header.addView(mHeaderBadge);
        root.addView(header);
        root.addView(UiStyle.makeDivider(this));

        // Status Card
        LinearLayout statusCard = UiStyle.makeCard(this, false);
        mStatusView = new TextView(this);
        mStatusView.setTextColor(UiStyle.INK_BLACK);
        mStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        mStatusView.setLineSpacing(UiStyle.dp(this, 3), 1f);
        statusCard.addView(mStatusView);

        mPermSummaryView = new TextView(this);
        mPermSummaryView.setTextColor(UiStyle.INK_MUTED);
        mPermSummaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        mPermSummaryView.setPadding(0, UiStyle.dp(this, 6), 0, 0);
        statusCard.addView(mPermSummaryView);
        root.addView(statusCard);

        // Permission Setup Card (shown prominently only when needed)
        mPermCard = UiStyle.makeCard(this, true);
        TextView permTitle = new TextView(this);
        permTitle.setText("필수 권한 설정이 필요합니다");
        permTitle.setTextColor(UiStyle.INK_BLACK);
        permTitle.setTypeface(null, Typeface.BOLD);
        permTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        mPermCard.addView(permTitle);

        mBtnOverlayPerm = UiStyle.makePrimaryBtn(this, "1. 다른 앱 위에 표시 권한 허용", true,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    }
                });
        mPermCard.addView(mBtnOverlayPerm);

        mBtnA11yPerm = UiStyle.makePrimaryBtn(this, "2. 접근성 서비스 켜기 (자동활성·스크롤소거)", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    }
                });
        mPermCard.addView(mBtnA11yPerm);
        root.addView(mPermCard);

        // Watched Apps Section
        LinearLayout appsHdr = new LinearLayout(this);
        appsHdr.setOrientation(LinearLayout.HORIZONTAL);
        appsHdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView appsTitle = UiStyle.makeSectionHeader(this, "대상 외부 필기 앱");
        appsTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnAddApp = UiStyle.makeBadge(this, "+ 앱 추가", true);
        btnAddApp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddAppDialog(); }
        });
        appsHdr.addView(appsTitle);
        appsHdr.addView(btnAddApp);
        root.addView(appsHdr);

        mAppsContainer = new LinearLayout(this);
        mAppsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(mAppsContainer);

        // Selected App Tuning Card
        root.addView(UiStyle.makeSectionHeader(this, "선택 앱 필기 · 소거 튜닝"));
        mEditorContainer = UiStyle.makeCard(this, false);
        root.addView(mEditorContainer);

        // Service Control Section
        root.addView(UiStyle.makeSectionHeader(this, "서비스 제어"));
        LinearLayout ctrlCard = UiStyle.makeCard(this, false);
        mBtnManualToggle = UiStyle.makePrimaryBtn(this, "수동 고정 모드 시작", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { toggleManualService(); }
                });
        ctrlCard.addView(mBtnManualToggle);

        ctrlCard.addView(UiStyle.makeRow(
                UiStyle.makeChip(this, "대상 앱 + 구역설정", true, new View.OnClickListener() {
                    @Override public void onClick(View v) { launchAppAndGuide(mSelectedPkg); }
                }),
                UiStyle.makeChip(this, "임시 잉크 비우기", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startService(new Intent(MainActivity.this, RapidDrawService.class)
                                .setAction(RapidDrawService.ACTION_CLEAR));
                    }
                }),
                UiStyle.makeChip(this, "서비스 종료", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        mStore.setManualMode(false);
                        startService(new Intent(MainActivity.this, RapidDrawService.class)
                                .setAction(RapidDrawService.ACTION_STOP));
                        mHandler.postDelayed(new Runnable() {
                            @Override public void run() { refreshAll(); }
                        }, 250);
                    }
                })
        ));
        root.addView(ctrlCard);

        setContentView(scroll);
        refreshAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        sVisible = true;
        refreshAll();
        mHandler.postDelayed(mTick, 800);
    }

    @Override
    protected void onPause() {
        sVisible = false;
        mHandler.removeCallbacks(mTick);
        super.onPause();
    }

    private void refreshAll() {
        refreshStatusOnly();
        rebuildAppsList();
        rebuildEditorCard();
    }

    private void refreshStatusOnly() {
        boolean canOverlay = Settings.canDrawOverlays(this);
        boolean a11yOn = isAccessibilityEnabled();

        mPermCard.setVisibility((canOverlay && a11yOn) ? View.GONE : View.VISIBLE);
        mBtnOverlayPerm.setVisibility(canOverlay ? View.GONE : View.VISIBLE);
        mBtnA11yPerm.setVisibility(a11yOn ? View.GONE : View.VISIBLE);

        mHeaderBadge.setText(RapidDrawService.sRunning ? "활성 ON" : (RapidDrawService.sServiceAlive ? "대기 중" : "중지"));
        mHeaderBadge.setBackground(UiStyle.box(this,
                RapidDrawService.sRunning ? UiStyle.INK_BLACK : UiStyle.FILL_SOFT,
                UiStyle.INK_BLACK, 1, 20));
        mHeaderBadge.setTextColor(RapidDrawService.sRunning ? Color.WHITE : UiStyle.INK_BLACK);

        mStatusView.setText(
                "상태: " + RapidDrawService.sLastStatus + "\n"
                        + "누적 EMR 이벤트: " + RapidDrawService.sEventCount + "건"
                        + "  ·  스크롤 자동 소거: " + RapidDrawAccessibilityService.sScrollClearCount + "회"
        );
        mPermSummaryView.setText(
                "오버레이 권한: " + (canOverlay ? "✓ 허용" : "✗ 필요")
                        + "   |   접근성 감시: " + (a11yOn ? "✓ 연결됨" : "✗ 꺼짐")
        );

        boolean manualActive = mStore.isManualMode() && RapidDrawService.sRunning;
        mBtnManualToggle.setText(manualActive ? "수동 고정 모드 끄기 (현재 ON)" : "수동 고정 모드로 바로 테스트");
        mBtnManualToggle.setBackground(UiStyle.box(this,
                manualActive ? UiStyle.INK_BLACK : Color.WHITE, UiStyle.INK_BLACK, 2, 10));
        mBtnManualToggle.setTextColor(manualActive ? Color.WHITE : UiStyle.INK_BLACK);
    }

    private void rebuildAppsList() {
        mAppsContainer.removeAllViews();
        Set<String> pkgs = mStore.getWatchedPackages();
        PackageManager pm = getPackageManager();
        for (final String pkg : pkgs) {
            final AppProfileStore.AppProfile prof = mStore.getProfile(pkg, mScreenW, mScreenH);
            String appLabel = pkg;
            Drawable icon = null;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                appLabel = pm.getApplicationLabel(ai).toString();
                icon = pm.getApplicationIcon(ai);
            } catch (PackageManager.NameNotFoundException ignored) {
                appLabel = pkg + " (미설치)";
            }

            boolean sel = pkg.equals(mSelectedPkg);
            LinearLayout card = UiStyle.makeCard(this, sel);

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            topRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mSelectedPkg = pkg;
                    mStore.setLastTargetPackage(pkg);
                    refreshAll();
                }
            });

            if (icon != null) {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(icon);
                iv.setColorFilter(mGrayFilter);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                        UiStyle.dp(this, 36), UiStyle.dp(this, 36));
                ilp.setMargins(0, 0, UiStyle.dp(this, 10), 0);
                iv.setLayoutParams(ilp);
                topRow.addView(iv);
            }

            LinearLayout infoCol = new LinearLayout(this);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvName = new TextView(this);
            tvName.setText(appLabel);
            tvName.setTextColor(UiStyle.INK_BLACK);
            tvName.setTypeface(null, Typeface.BOLD);
            tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            TextView tvSub = new TextView(this);
            tvSub.setText("굵기 " + prof.penWidth + "  ·  " + prof.summary(mScreenW, mScreenH));
            tvSub.setTextColor(UiStyle.INK_MUTED);
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            infoCol.addView(tvName);
            infoCol.addView(tvSub);
            topRow.addView(infoCol);

            TextView badge = UiStyle.makeBadge(this, prof.enabled ? "활성" : "꺼짐", prof.enabled);
            badge.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prof.enabled = !prof.enabled;
                    mStore.saveProfile(prof);
                    refreshAll();
                }
            });
            topRow.addView(badge);
            card.addView(topRow);

            LinearLayout btnRow = UiStyle.makeRow(
                    UiStyle.makeChip(this, "앱 열고 구역 설정", sel, new View.OnClickListener() {
                        @Override public void onClick(View v) { launchAppAndGuide(pkg); }
                    }),
                    UiStyle.makeChip(this, sel ? "편집 중" : "설정 선택", false, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            mSelectedPkg = pkg;
                            mStore.setLastTargetPackage(pkg);
                            refreshAll();
                        }
                    }),
                    UiStyle.makeChip(this, "삭제", false, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            mStore.setPackageWatched(pkg, false);
                            if (pkg.equals(mSelectedPkg)) {
                                mSelectedPkg = AppProfileStore.DEFAULT_TARGET_PKG;
                            }
                            refreshAll();
                        }
                    })
            );
            btnRow.setPadding(0, UiStyle.dp(this, 8), 0, 0);
            card.addView(btnRow);
            mAppsContainer.addView(card);
        }
    }

    private void rebuildEditorCard() {
        mEditorContainer.removeAllViews();
        final AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);

        TextView targetTv = new TextView(this);
        targetTv.setText("대상: " + p.packageName + "\n허용 구역: " + p.toRect(mScreenW, mScreenH).toShortString());
        targetTv.setTextColor(UiStyle.INK_BLACK);
        targetTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        mEditorContainer.addView(targetTv);

        // Pen Width Section
        mEditorContainer.addView(UiStyle.makeLabel(this, "OSD 임시 선 굵기 (현재: " + p.penWidth + ")"));
        mEditorContainer.addView(UiStyle.makeRow(
                UiStyle.makeChip(this, "0.3", Math.abs(p.penWidth - 0.3f) < 0.05f, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenWidth(0.3f); }
                }),
                UiStyle.makeChip(this, "0.6", Math.abs(p.penWidth - 0.6f) < 0.05f, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenWidth(0.6f); }
                }),
                UiStyle.makeChip(this, "1.2", Math.abs(p.penWidth - 1.2f) < 0.05f, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenWidth(1.2f); }
                }),
                UiStyle.makeChip(this, "2.5", Math.abs(p.penWidth - 2.5f) < 0.05f, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenWidth(2.5f); }
                }),
                UiStyle.makeChip(this, "5.0", Math.abs(p.penWidth - 5.0f) < 0.05f, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenWidth(5.0f); }
                })
        ));
        mEditorContainer.addView(UiStyle.makeRow(
                UiStyle.makeChip(this, "굵기 -0.2", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjustPenWidth(-0.2f); }
                }),
                UiStyle.makeChip(this, "굵기 +0.2", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjustPenWidth(0.2f); }
                }),
                UiStyle.makeChip(this, "볼펜(고정)", p.penType == 0, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenType(0); }
                }),
                UiStyle.makeChip(this, "필압 연동", p.penType == 1, new View.OnClickListener() {
                    @Override public void onClick(View v) { setPenType(1); }
                })
        ));

        // Clear Mode & Delay Section
        mEditorContainer.addView(UiStyle.makeLabel(this, "임시 선 소거 방식 및 지연 시간"));
        mEditorContainer.addView(UiStyle.makeRow(
                UiStyle.makeChip(this, "연속 유휴", p.maxHoldMs == 0, new View.OnClickListener() {
                    @Override public void onClick(View v) { setMaxHold(0); }
                }),
                UiStyle.makeChip(this, "최대 2초 상한", p.maxHoldMs == 2000, new View.OnClickListener() {
                    @Override public void onClick(View v) { setMaxHold(2000); }
                }),
                UiStyle.makeChip(this, "최대 3초 상한", p.maxHoldMs == 3000, new View.OnClickListener() {
                    @Override public void onClick(View v) { setMaxHold(3000); }
                })
        ));
        mEditorContainer.addView(UiStyle.makeRow(
                UiStyle.makeChip(this, "500ms", p.clearDelayMs == 500, new View.OnClickListener() {
                    @Override public void onClick(View v) { setDelay(500); }
                }),
                UiStyle.makeChip(this, "700ms", p.clearDelayMs == 700, new View.OnClickListener() {
                    @Override public void onClick(View v) { setDelay(700); }
                }),
                UiStyle.makeChip(this, "900ms", p.clearDelayMs == 900, new View.OnClickListener() {
                    @Override public void onClick(View v) { setDelay(900); }
                }),
                UiStyle.makeChip(this, "1300ms", p.clearDelayMs == 1300, new View.OnClickListener() {
                    @Override public void onClick(View v) { setDelay(1300); }
                })
        ));

        // Scroll & Rotation Section
        mEditorContainer.addView(UiStyle.makeLabel(this, "스크롤 즉시 소거 · 화면 방향"));
        mEditorContainer.addView(UiStyle.makeRow(
                UiStyle.makeChip(this, "스크롤 즉시소거 ON", p.clearOnScroll, new View.OnClickListener() {
                    @Override public void onClick(View v) { setScrollClear(true); }
                }),
                UiStyle.makeChip(this, "OFF", !p.clearOnScroll, new View.OnClickListener() {
                    @Override public void onClick(View v) { setScrollClear(false); }
                }),
                UiStyle.makeChip(this, "회전: 자동", p.rotateMode < 0, new View.OnClickListener() {
                    @Override public void onClick(View v) { setRotate(-1); }
                }),
                UiStyle.makeChip(this, "0", p.rotateMode == 0, new View.OnClickListener() {
                    @Override public void onClick(View v) { setRotate(0); }
                }),
                UiStyle.makeChip(this, "1", p.rotateMode == 1, new View.OnClickListener() {
                    @Override public void onClick(View v) { setRotate(1); }
                })
        ));
    }

    private void launchAppAndGuide(final String pkg) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "먼저 오버레이 권한을 허용하세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch == null) {
            Toast.makeText(this, "실행할 수 없는 앱입니다: " + pkg, Toast.LENGTH_SHORT).show();
            return;
        }
        mSelectedPkg = pkg;
        mStore.setLastTargetPackage(pkg);
        startActivity(launch);
        mHandler.postDelayed(new Runnable() {
            @Override public void run() {
                startForegroundService(new Intent(MainActivity.this, RapidDrawService.class)
                        .setAction(RapidDrawService.ACTION_OPEN_GUIDE)
                        .putExtra(RapidDrawService.EXTRA_PACKAGE, pkg));
            }
        }, 1200);
    }

    private void showAddAppDialog() {
        final PackageManager pm = getPackageManager();
        List<ApplicationInfo> all = pm.getInstalledApplications(0);
        final List<ApplicationInfo> candidates = new ArrayList<>();
        for (ApplicationInfo ai : all) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0
                    && !ai.packageName.equals(getPackageName())
                    && pm.getLaunchIntentForPackage(ai.packageName) != null) {
                candidates.add(ai);
            }
        }
        Collections.sort(candidates, new Comparator<ApplicationInfo>() {
            @Override public int compare(ApplicationInfo a, ApplicationInfo b) {
                return pm.getApplicationLabel(a).toString()
                        .compareToIgnoreCase(pm.getApplicationLabel(b).toString());
            }
        });
        String[] labels = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            ApplicationInfo ai = candidates.get(i);
            labels[i] = pm.getApplicationLabel(ai) + "\n(" + ai.packageName + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("대상 외부 필기 앱 추가")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String pkg = candidates.get(which).packageName;
                        mStore.setPackageWatched(pkg, true);
                        mSelectedPkg = pkg;
                        mStore.setLastTargetPackage(pkg);
                        refreshAll();
                    }
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void toggleManualService() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "먼저 오버레이 권한을 허용하세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean next = !(mStore.isManualMode() && RapidDrawService.sRunning);
        mStore.setManualMode(next);
        Intent i = new Intent(this, RapidDrawService.class)
                .putExtra(RapidDrawService.EXTRA_PACKAGE, mSelectedPkg);
        if (next) {
            i.setAction(RapidDrawService.ACTION_START);
            startForegroundService(i);
        } else {
            i.setAction(isAccessibilityEnabled()
                    ? RapidDrawService.ACTION_APP_INACTIVE
                    : RapidDrawService.ACTION_STOP);
            startService(i);
        }
        mHandler.postDelayed(new Runnable() {
            @Override public void run() { refreshAll(); }
        }, 300);
    }

    private void setMaxHold(int ms) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        p.maxHoldMs = ms;
        mStore.saveProfile(p);
        reloadService();
        refreshAll();
    }

    private void setDelay(int ms) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        p.clearDelayMs = ms;
        mStore.saveProfile(p);
        reloadService();
        refreshAll();
    }

    private void setScrollClear(boolean on) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        p.clearOnScroll = on;
        mStore.saveProfile(p);
        reloadService();
        refreshAll();
    }

    private void setPenWidth(float w) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        p.penWidth = Math.round(Math.max(0.2f, Math.min(10.0f, w)) * 10f) / 10f;
        mStore.saveProfile(p);
        reloadService();
        refreshAll();
    }

    private void adjustPenWidth(float delta) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        setPenWidth(p.penWidth + delta);
    }

    private void setPenType(int type) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        p.penType = type;
        mStore.saveProfile(p);
        reloadService();
        refreshAll();
    }

    private void setRotate(int r) {
        AppProfileStore.AppProfile p = mStore.getProfile(mSelectedPkg, mScreenW, mScreenH);
        p.rotateMode = r;
        mStore.saveProfile(p);
        reloadService();
        refreshAll();
    }

    private void reloadService() {
        if (RapidDrawService.sServiceAlive) {
            startService(new Intent(this, RapidDrawService.class)
                    .setAction(RapidDrawService.ACTION_RELOAD)
                    .putExtra(RapidDrawService.EXTRA_PACKAGE, mSelectedPkg));
        }
    }

    private boolean isAccessibilityEnabled() {
        String target = getPackageName() + "/" + RapidDrawAccessibilityService.class.getName();
        String enabled = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;
        return enabled.contains(target)
                || enabled.contains(getPackageName() + "/.RapidDrawAccessibilityService");
    }
}
