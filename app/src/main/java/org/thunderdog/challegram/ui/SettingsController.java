/*
 * This file is a part of Telegram X
 * Copyright © 2014 (tgx-android@pm.me)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 *
 * File created on 16/11/2016
 */
package org.thunderdog.challegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.annotation.IntDef;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.collection.SparseArrayCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.BuildConfig;
import org.thunderdog.challegram.N;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.U;
import org.thunderdog.challegram.component.attach.AvatarPickerManager;
import org.thunderdog.challegram.component.attach.MediaLayout;
import org.thunderdog.challegram.component.base.SettingView;
import org.thunderdog.challegram.config.Config;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TD;
import org.thunderdog.challegram.data.TGMessage;
import org.thunderdog.challegram.data.TGStickerSetInfo;
import org.thunderdog.challegram.loader.AvatarReceiver;
import org.thunderdog.challegram.loader.ImageGalleryFile;
import org.thunderdog.challegram.navigation.ActivityResultHandler;
import org.thunderdog.challegram.navigation.BackHeaderButton;
import org.thunderdog.challegram.navigation.ComplexHeaderView;
import org.thunderdog.challegram.navigation.ComplexRecyclerView;
import org.thunderdog.challegram.navigation.HeaderButton;
import org.thunderdog.challegram.navigation.HeaderView;
import org.thunderdog.challegram.navigation.Menu;
import org.thunderdog.challegram.navigation.MoreDelegate;
import org.thunderdog.challegram.navigation.NavigationController;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.support.ViewSupport;
import org.thunderdog.challegram.telegram.CallProblems;
import org.thunderdog.challegram.telegram.ConnectionListener;
import org.thunderdog.challegram.telegram.GlobalCallProblemsListener;
import org.thunderdog.challegram.telegram.GlobalTokenStateListener;
import org.thunderdog.challegram.telegram.SessionListener;
import org.thunderdog.challegram.telegram.StickersListener;
import org.thunderdog.challegram.telegram.TGLegacyManager;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibCache;
import org.thunderdog.challegram.telegram.TdlibManager;
import org.thunderdog.challegram.telegram.TdlibNotificationManager;
import org.thunderdog.challegram.telegram.TdlibOptionListener;
import org.thunderdog.challegram.telegram.TdlibUi;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.Strings;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.tool.Views;
import org.thunderdog.challegram.unsorted.Settings;
import org.thunderdog.challegram.unsorted.Size;
import org.thunderdog.challegram.util.AppBuildInfo;
import org.thunderdog.challegram.util.AppUpdater;
import org.thunderdog.challegram.util.OptionDelegate;
import org.thunderdog.challegram.util.PullRequest;
import org.thunderdog.challegram.util.StringList;
import org.thunderdog.challegram.util.text.Text;
import org.thunderdog.challegram.util.text.TextColorSets;
import org.thunderdog.challegram.util.text.TextWrapper;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import me.vkryl.android.AppInstallationUtil;
import me.vkryl.android.widget.FrameLayoutFix;
import me.vkryl.core.ArrayUtils;
import me.vkryl.core.ColorUtils;
import me.vkryl.core.StringUtils;
import me.vkryl.core.collection.IntList;
import me.vkryl.core.lambda.CancellableRunnable;
import me.vkryl.core.reference.ReferenceList;
import tgx.td.ChatId;
import tgx.td.Td;

public class SettingsController extends ViewController<Void> implements
  View.OnClickListener, ComplexHeaderView.Callback,
  Menu, MoreDelegate, OptionDelegate,
  TdlibCache.MyUserDataChangeListener, ConnectionListener, StickersListener, MediaLayout.MediaGalleryCallback,
  ActivityResultHandler, View.OnLongClickListener, SessionListener, GlobalTokenStateListener, TdlibCache.UserDataChangeListener,
  TdlibOptionListener, GlobalCallProblemsListener {

  private final AvatarPickerManager avatarPickerManager;
  private ComplexHeaderView headerCell;
  private ComplexRecyclerView contentView;
  private SettingsAdapter adapter;

  public SettingsController (Context context, Tdlib tdlib) {
    super(context, tdlib);
    avatarPickerManager = new AvatarPickerManager(this);
  }

  @Override
  public int getId () {
    return R.id.controller_settings;
  }

  @Override
  protected int getBackButton () {
    return BackHeaderButton.TYPE_BACK;
  }

  private boolean oneShot;

  @Override
  public void onFocus () {
    super.onFocus();
    contentView.setFactorLocked(false);
    stickerSetsPreloader.preloadStickers();
    emojiPacksPreloader.preloadStickers();
    if (!oneShot) {
      oneShot = true;
      tdlib.listeners().subscribeToStickerUpdates(this);
    } else {
      // Problems may have been fixed on the screens opened from here
      CallProblems.refresh(tdlib);
      checkErrors(true);
      loadActiveSessions();
    }
  }

  private CancellableRunnable supportOpen;

  private void cancelSupportOpen () {
    if (supportOpen != null) {
      supportOpen.cancel();
      supportOpen = null;
    }
  }

  @Override
  public void onBlur () {
    super.onBlur();
    contentView.setFactorLocked(true);
    cancelSupportOpen();
  }

  @Override
  protected int getHeaderIconColorId () {
    return headerCell != null && !headerCell.isCollapsed() ? ColorId.white : ColorId.headerIcon;
  }

  @Override
  protected int getHeaderHeight () {
    return (int) (Size.getHeaderPortraitSize() + Size.getHeaderSizeDifference(true) * contentView.getScrollFactor());
  }

  @Override
  protected int getMaximumHeaderHeight () {
    return Size.getHeaderBigPortraitSize(true);
  }

  @Override
  protected int getFloatingButtonId () {
    return R.drawable.baseline_edit_24;
  }

  @Override
  protected int getMenuId () {
    return R.id.menu_more_settings;
  }

  @Override
  public void fillMenuItems (int id, HeaderView header, LinearLayout menu) {
    if (id == R.id.menu_more_settings) {
      header.addMoreButton(menu, this);
    }
  }

  @Override
  public void onMenuItemPressed (int id, View view) {
    if (id == R.id.menu_btn_more) {
      showMore(new int[] {R.id.more_btn_logout}, new String[] {Lang.getString(R.string.LogOut)}, 0);
    }
  }

  @Override
  public boolean onOptionItemPressed (View optionItemView, int id) {
    return tdlib.ui().handleProfileOption(this, id, tdlib.myUser());
  }

  @Override
  protected void onFloatingButtonPressed () {
    EditNameController editNameController = new EditNameController(context, tdlib);
    editNameController.setMode(EditNameController.Mode.RENAME_SELF);
    navigateTo(editNameController);
  }

  // https://bitbucket.org/challegram/challegram/issues/416
  private float textSize;
  @Override
  public void onPrepareToShow () {
    super.onPrepareToShow();
    if (adapter != null) {
      float textSize = Settings.instance().getChatFontSize();
      if (this.textSize != 0 && this.textSize != textSize) {
        int i = adapter.indexOfViewById(R.id.btn_bio);
        if (i != -1) {
          View view = contentView.getLayoutManager().findViewByPosition(i);
          if (view != null) {
            view.requestLayout();
          } else {
            adapter.notifyItemChanged(i);
          }
        }
      }
      this.textSize = textSize;
    }
    checkErrors(true);
  }

  @Override
  public void onMoreItemPressed (int id) {
    if (id == R.id.menu_btn_more) {
      tdlib.ui().logOut(this, true);
    } else {
      tdlib.ui().handleProfileMore(this, id, tdlib.myUser(), null);
    }
  }

  @Override
  protected void attachNavigationController (NavigationController navigationController) {
    super.attachNavigationController(navigationController);
    contentView.setFloatingButton(navigationController.getFloatingButton());
  }

  @Override
  protected void detachNavigationController () {
    super.detachNavigationController();
    contentView.setFloatingButton(null);
  }

  @Override
  public View getCustomHeaderCell () {
    return headerCell;
  }

  private void changeProfilePhoto () {
    avatarPickerManager.showMenuForProfile(headerCell, false);
  }

  @Override
  public void onActivityResult (int requestCode, int resultCode, Intent data) {
    avatarPickerManager.handleActivityResult(requestCode, resultCode, data, AvatarPickerManager.MODE_PROFILE, null, null);
  }

  private boolean hasNotificationError;
  private int notificationErrorDescriptionRes;
  private long problematicChatId;

  private int getNotificationErrorDescription () {
    this.problematicChatId = 0;
    @TdlibNotificationManager.Status int status = tdlib.notifications().getNotificationBlockStatus();
    switch (status) {
      case TdlibNotificationManager.Status.BLOCKED_ALL:
        return R.string.NotificationsErrorBlocked;
      case TdlibNotificationManager.Status.MISSING_PERMISSION:
        return R.string.NotificationsErrorPermission;
      case TdlibNotificationManager.Status.BLOCKED_CATEGORY:
        return R.string.NotificationsErrorBlockedCategory;
      case TdlibNotificationManager.Status.BACKGROUND_RESTRICTED:
        return R.string.NotificationsErrorBackgroundRestricted;
      case TdlibNotificationManager.Status.DISABLED_SYNC:
      case TdlibNotificationManager.Status.DISABLED_APP_SYNC:
      case TdlibNotificationManager.Status.PUSH_SERVICE_MISSING:
      case TdlibNotificationManager.Status.PUSH_SERVICE_ERROR:
        return R.string.NotificationsErrorBackground;
      case TdlibNotificationManager.Status.INTERNAL_ERROR: {
        this.problematicChatId = tdlib.settings().getLastNotificationProblematicChat();
        if (problematicChatId != 0) {
          TdApi.Chat chat = tdlib.chatSync(problematicChatId);
          if (chat != null) {
            return R.string.NotificationsErrorErrorChat;
          }
        }
        return R.string.NotificationsErrorError;
      }
      case TdlibNotificationManager.Status.ACCOUNT_NOT_SELECTED:
        return R.string.NotificationsErrorUnselected;
      case TdlibNotificationManager.Status.NOT_BLOCKED:
        break;
    }

    return tdlib.notifications().getBlockedScopesDescription();
  }

  private void checkErrors (boolean updateList) {
    checkNotificationErrors(updateList);
    checkCallErrors(updateList);
  }

  private void checkNotificationErrors (boolean updateList) {
    long oldProblematicChatId = this.problematicChatId;
    boolean hasNotificationError = tdlib.notifications().hasLocalNotificationProblem();
    int notificationErrorDescriptionRes = hasNotificationError ? getNotificationErrorDescription() : 0;
    boolean hadDescription = this.notificationErrorDescriptionRes != 0;
    boolean hasDescription = notificationErrorDescriptionRes != 0;

    if (this.hasNotificationError != hasNotificationError || (hasNotificationError && (this.notificationErrorDescriptionRes != notificationErrorDescriptionRes || this.problematicChatId != oldProblematicChatId))) {
      this.hasNotificationError = hasNotificationError;
      this.notificationErrorDescriptionRes = notificationErrorDescriptionRes;
      if (updateList) {
        updateErrorRow(R.id.btn_notificationSettings, hadDescription, hasDescription);
      }
    } else {
      this.notificationErrorDescriptionRes = notificationErrorDescriptionRes;
    }
  }

  private @StringRes int callErrorDescriptionRes;
  private long problematicCallChatId;

  private @StringRes int getCallErrorDescription () {
    this.problematicCallChatId = 0;
    if (CallProblems.isOffForDevice(tdlib)) {
      return R.string.CallProblemOffForDevice;
    }
    @CallProblems.Type int problem = CallProblems.getOfSettings(tdlib);
    if (problem == CallProblems.Type.DISPLAY_FAILED) {
      problematicCallChatId = tdlib.settings().getLastCallProblematicChat();
      if (problematicCallChatId != 0) {
        return R.string.CallProblemFailedFrom;
      }
    }
    return CallProblems.getDescription(problem);
  }

  private void checkCallErrors (boolean updateList) {
    if (!BuildConfig.CALLS_AVAILABLE) {
      return;
    }
    long oldProblematicCallChatId = this.problematicCallChatId;
    int callErrorDescriptionRes = getCallErrorDescription();
    if (this.callErrorDescriptionRes != callErrorDescriptionRes ||
      this.problematicCallChatId != oldProblematicCallChatId) {
      boolean hadDescription = this.callErrorDescriptionRes != 0;
      this.callErrorDescriptionRes = callErrorDescriptionRes;
      if (updateList) {
        updateErrorRow(R.id.btn_callSettings, hadDescription, callErrorDescriptionRes != 0);
      }
    }
  }

  private void updateErrorRow (int id, boolean hadDescription, boolean hasDescription) {
    if (adapter == null) {
      return;
    }
    int position = adapter.indexOfViewById(id);
    if (position != -1) {
      final ListItem item = adapter.getItems().get(position);
      if (hadDescription != hasDescription) {
        item.setViewType(hasDescription ?
          ListItem.TYPE_VALUED_SETTING_COMPACT :
          ListItem.TYPE_SETTING
        );
        adapter.notifyItemChanged(position);
      } else {
        adapter.updateValuedSettingByPosition(position);
      }
    }
  }

  @Override
  public void onTokenStateChanged (int newState, @Nullable String error, @Nullable Throwable fullError) {
    runOnUiThreadOptional(() -> {
      checkErrors(true);
    });
  }

  @Override
  public void onActivityResume () {
    super.onActivityResume();
    checkErrors(true);
  }

  private void updateButtonsColor () {
    if (headerView != null) {
      headerView.getBackButton().setColor(ColorUtils.fromToArgb(Theme.headerBackColor(), Color.WHITE, headerCell != null ? headerCell.getAvatarExpandFactor() : 0f));
      headerView.updateButtonsTransform(getMenuId(), this, getTransformFactor());
    }
  }

  @Override
  protected void applyHeaderMenuTransform (LinearLayout menu, float factor) {
    super.applyHeaderMenuTransform(menu, factor);
    for (int i = 0; i < menu.getChildCount(); i++ ){
      View v = menu.getChildAt(i);
      if (v instanceof HeaderButton) {
        ((HeaderButton) v).setThemeColorId(ColorId.headerIcon, ColorId.white, headerCell != null ? headerCell.getAvatarExpandFactor() : 0f);
      }
    }
  }

  private AppBuildInfo previousBuildInfo;

  @Override
  public boolean supportsBottomInset () {
    return true;
  }

  @Override
  protected void onBottomInsetChanged (int extraBottomInset, int extraBottomInsetWithoutIme, boolean isImeInset) {
    super.onBottomInsetChanged(extraBottomInset, extraBottomInsetWithoutIme, isImeInset);
    Views.applyBottomInset(contentView, extraBottomInset);
  }

  @Override
  protected View onCreateView (Context context) {
    this.headerCell = new ComplexHeaderView(context, tdlib, this);
    this.headerCell.setAvatarExpandListener((headerView1, expandFactor, byCollapse, allowanceFactor, collapseFactor) -> updateButtonsColor());
    this.headerCell.setAllowEmptyClick();
    this.headerCell.initWithController(this, true);
    this.headerCell.setInnerMargins(Screen.dp(56f), Screen.dp(49f));
    this.headerCell.setPhotoOpenCallback(this);
    this.headerCell.setOnEmojiStatusClickListener(v -> {
      EmojiStatusSelectorEmojiPage.Wrapper c = new EmojiStatusSelectorEmojiPage.Wrapper(context, tdlib, SettingsController.this, new EmojiStatusSelectorEmojiPage.AnimationsEmojiStatusSetDelegate() {
        @Override
        public void onAnimationStart () {
          headerCell.setIgnoreDrawEmojiStatus(true);
        }

        @Override
        public void onAnimationEnd () {
          headerCell.setIgnoreDrawEmojiStatus(false);
        }

        @Override
        public int getDestX () {
          return headerCell.getEmojiStatusLastDrawX() + Screen.dp(12);
        }

        @Override
        public int getDestY () {
          return headerCell.getEmojiStatusLastDrawY() + Screen.dp(12);
        }
      });
      c.show();
    });
    updateHeader();

    initMyUser();

    this.contentView = new ComplexRecyclerView(context, this);
    Views.applyBottomInset(contentView, extraBottomInset);
    this.contentView.setHasFixedSize(true);
    this.contentView.setHeaderView(headerCell, this);
    this.contentView.setItemAnimator(null);
    ViewSupport.setThemedBackground(contentView, ColorId.background, this);
    this.contentView.setLayoutManager(new LinearLayoutManager(context, RecyclerView.VERTICAL, false));
    this.contentView.setLayoutParams(FrameLayoutFix.newParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    this.adapter = new SettingsAdapter(this) {
      @Override
      public void setValuedSetting (ListItem item, SettingView view, boolean isUpdate) {
        // Keep the existing setting row, hit target and click handling.
        if (item.getViewType() == ListItem.TYPE_SETTING ||
            item.getViewType() == ListItem.TYPE_INFO_SETTING ||
            item.getViewType() == ListItem.TYPE_INFO_MULTILINE ||
            item.getViewType() == ListItem.TYPE_VALUED_SETTING_COMPACT) {
          MarupXLoginArtwork.styleProfileRow(view);
        }
        boolean hasError = false;
        boolean hasProblem = false;
        final int itemId = item.getId();
        if (itemId == R.id.btn_notificationSettings) {
          checkNotificationErrors(false);
          hasProblem = hasNotificationError;
          item.setIconRes(hasProblem ?
            R.drawable.baseline_notification_important_24 :
            R.drawable.baseline_notifications_24
          );
          view.setIcon(item.getIconResource());
        } else if (itemId == R.id.btn_callSettings) {
          checkCallErrors(false);
          hasProblem = callErrorDescriptionRes != 0;
          item.setIconRes(hasProblem ?
            R.drawable.baseline_call_alert_24 :
            R.drawable.baseline_call_settings_24
          );
          view.setIcon(item.getIconResource());
        } else if (itemId == R.id.btn_devices) {
          hasError = sessions != null && sessions.incompleteLoginAttempts.length > 0;
        }
        view.setIconColorId(hasProblem ? ColorId.iconNegative : ColorId.icon);
        view.setUnreadCounter(hasError ? Tdlib.CHAT_FAILED : 0, false, isUpdate);
        if (itemId == R.id.btn_sourceCode) {
          PullRequest specificPullRequest = (PullRequest) item.getData();
          CharSequence buildInfoShort;
          if (specificPullRequest != null) {
            buildInfoShort = Lang.getString(R.string.CommitInfo,
              (target, argStart, argEnd, argIndex, needFakeBold) -> argIndex == 0 ? Lang.newCodeSpan(needFakeBold) : null,
              specificPullRequest.getCommit(),
              Lang.getUTCTimestamp(specificPullRequest.getCommitDate(), TimeUnit.SECONDS)
            );
          } else {
            buildInfoShort = Lang.getString(R.string.CommitInfo,
              (target, argStart, argEnd, argIndex, needFakeBold) -> argIndex == 0 ? Lang.newCodeSpan(needFakeBold) : null,
              BuildConfig.COMMIT,
              Lang.getUTCTimestamp(BuildConfig.COMMIT_DATE, TimeUnit.SECONDS)
            );
            if (BuildConfig.PULL_REQUEST_ID.length > 0) {
              SpannableStringBuilder b = new SpannableStringBuilder(buildInfoShort).append(" + ");
              if (BuildConfig.PULL_REQUEST_ID.length > 1) {
                b.append(Lang.plural(R.string.xPRs, BuildConfig.PULL_REQUEST_ID.length));
              } else {
                b.append(Lang.getString(R.string.PR, BuildConfig.PULL_REQUEST_ID[0]));
              }
              buildInfoShort = b;
            }
          }
          view.setData(buildInfoShort);
        } else if (itemId == R.id.btn_tdlib) {
          view.setData(TdlibUi.getTdlibVersionSignature());
        } else if (itemId == R.id.btn_sourceCodeChanges) {
          String previousVersionName = previousBuildInfo.getVersionName();
          int index = previousVersionName.indexOf('-');
          if (index != -1) {
            previousVersionName = previousVersionName.substring(0, index);
          }
          int dotCount = 0;
          for (int i = 0; i < previousVersionName.length(); i++) {
            if (previousVersionName.charAt(i) == '.') {
              dotCount++;
            }
          }
          if (dotCount == 2) { // Missing build no: 0.24.9
            previousVersionName = previousVersionName + "." + previousBuildInfo.getVersionCode();
          }
          view.setData(Lang.getString(R.string.ViewSourceCodeChangesSince, Lang.codeCreator(), previousVersionName, previousBuildInfo.getCommit()));
        } else if (itemId == R.id.btn_copyDebug) {
          view.setData(R.string.CopyReportDataInfo);
        } else if (itemId == R.id.btn_devices) {
          if (sessions == null) {
            view.setData(R.string.LoadingInformation);
          } else if (sessions.incompleteLoginAttempts.length > 0) {
            view.setData(Lang.pluralBold(R.string.XSignInAttempts, sessions.incompleteLoginAttempts.length));
          } else if (sessions.otherActiveSessions.length == 0) {
            view.setData(R.string.SignedInNoOtherSessions);
          } else if (sessions.otherActiveSessions.length == 1) {
            TdApi.Session otherSession = sessions.otherActiveSessions[0];
            if (sessions.otherDevicesCount == 1 && !StringUtils.isEmpty(otherSession.deviceModel)) {
              view.setData(Lang.getStringBold(R.string.SignedInOtherDevice, otherSession.deviceModel));
            } else {
              view.setData(Lang.getStringBold(R.string.SignedInOtherSession, otherSession.applicationName));
            }
          } else if (sessions.otherDevicesCount == 0) {
            view.setData(Lang.pluralBold(R.string.SignedInXOtherApps, sessions.otherActiveSessions.length));
          } else if (sessions.sessionCountOnCurrentDevice == 1) { // All sessions on other devices
            if (sessions.otherActiveSessions.length == sessions.otherDevicesCount) {
              view.setData(Lang.pluralBold(R.string.SignedInXOtherDevices, sessions.otherDevicesCount));
            } else {
              view.setData(Lang.getCharSequence(R.string.format_signedInAppsOnDevices, Lang.pluralBold(R.string.part_SignedInXApps, sessions.otherActiveSessions.length), Lang.pluralBold(R.string.part_SignedInXOtherDevices, sessions.otherDevicesCount)));
            }
          } else {
            view.setData(Lang.getCharSequence(R.string.format_signedInAppsOnDevices, Lang.pluralBold(R.string.part_SignedInXOtherApps, sessions.otherActiveSessions.length), Lang.pluralBold(R.string.part_SignedInXDevices, sessions.otherDevicesCount + 1)));
          }
        } else if (itemId == R.id.btn_notificationSettings) {
          if (notificationErrorDescriptionRes != 0) {
            if (notificationErrorDescriptionRes == R.string.NotificationsErrorErrorChat) {
              view.setData(Lang.getStringBold(notificationErrorDescriptionRes, tdlib.chatTitle(problematicChatId)));
            } else {
              view.setData(notificationErrorDescriptionRes);
            }
          }
        } else if (itemId == R.id.btn_callSettings) {
          if (callErrorDescriptionRes == R.string.CallProblemFailedFrom) {
            view.setData(Lang.getStringBold(callErrorDescriptionRes,
              tdlib.chatTitle(problematicCallChatId)));
          } else if (callErrorDescriptionRes != 0) {
            view.setData(callErrorDescriptionRes);
          }
        } else if (itemId == R.id.btn_suggestion) {
          TdApi.SuggestedAction action = (TdApi.SuggestedAction) item.getData();
          switch (action.getConstructor()) {
            case TdApi.SuggestedActionCheckPhoneNumber.CONSTRUCTOR:
              view.setText(obtainWrapper(Lang.getStringBold(R.string.ReminderCheckPhoneNumberText, originalPhoneNumber != null ? myPhone : Strings.ELLIPSIS), action.getConstructor()));
              break;
            case TdApi.SuggestedActionCheckPassword.CONSTRUCTOR:
              view.setText(obtainWrapper(Lang.getString(R.string.ReminderCheckTfaPasswordText), action.getConstructor()));
              break;
            case TdApi.SuggestedActionSetBirthdate.CONSTRUCTOR:
              view.setText(obtainWrapper(Lang.getString(R.string.ReminderSetBirthdateText), action.getConstructor()));
              break;
            case TdApi.SuggestedActionSetLoginEmailAddress.CONSTRUCTOR:
              view.setText(obtainWrapper(Lang.getString(R.string.ReminderSetLoginEmailText), action.getConstructor()));
              break;
            default:
              Td.assertSuggestedAction_17e8d183();
              throw Td.unsupported(action);
          }
        } else if (itemId == R.id.btn_birthdate) {
          if (userFull == null) {
            view.setData(R.string.LoadingInformation);
          } else if (userFull.birthdate == null) {
            view.setData(R.string.SetBirthdate);
          } else {
            view.setData(Lang.getBirthdate(userFull.birthdate, true, true));
          }
        } else if (itemId == R.id.btn_username) {
          if (myUsernames == null) {
            view.setData(R.string.LoadingUsername);
          } else if (StringUtils.isEmpty(myUsernames.editableUsername)) {
            view.setData(R.string.SetUpUsername);
          } else {
            int collectibleCount = Td.secondaryUsernamesCount(myUsernames);
            view.setData("@" + myUsernames.editableUsername + (collectibleCount != 0 ? " + " + Lang.pluralBold(R.string.xOtherUsernames, collectibleCount) : "")); // TODO multi-username support
          }
        } else if (itemId == R.id.btn_peer_id) {
          view.setData(Strings.buildCounter(tdlib.myUserId(true)));
        } else if (itemId == R.id.btn_phone) {
          view.setData(myPhone);
        } else if (itemId == R.id.btn_bio) {
          TdApi.FormattedText text;
          if (about == null) {
            text = TD.toFormattedText(Lang.getString(R.string.LoadingInformation), false);
          } else {
            TdApi.FormattedText about = SettingsController.this.about;
            if (Td.isEmpty(about)) {
              text = TD.toFormattedText(Lang.getString(R.string.BioNone), false);
            } else {
              text = about;
            }
          }
          view.setText(obtainWrapper(text, TdApi.SetBio.CONSTRUCTOR));
        }
      }
    };
    this.adapter.setOnLongClickListener(this);

    List<ListItem> items = adapter.getItems();
    ArrayUtils.ensureCapacity(items, 27);

    items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET));
    if (Settings.instance().showPeerIds()) {
      items.add(new ListItem(ListItem.TYPE_INFO_SETTING, R.id.btn_peer_id, R.drawable.baseline_identifier_24, R.string.UserId).setContentStrings(R.string.LoadingInformation, R.string.LoadingInformation));
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    }
    items.add(new ListItem(ListItem.TYPE_INFO_SETTING, R.id.btn_username, R.drawable.baseline_alternate_email_24, R.string.Username).setContentStrings(R.string.LoadingUsername, R.string.SetUpUsername));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_INFO_SETTING, R.id.btn_phone, R.drawable.baseline_phone_24, R.string.Phone));
    if (userFull != null && userFull.birthdate != null) {
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
      items.add(newBirthdateItem());
    }
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_INFO_MULTILINE, R.id.btn_bio, R.drawable.baseline_info_24, R.string.UserBio).setContentStrings(R.string.LoadingInformation, R.string.BioNone));
    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

    TdApi.SuggestedAction[] actions = tdlib.getSuggestedActions();
    int addedActionItems = 0;
    for (TdApi.SuggestedAction action : actions) {
      if (!Tdlib.isSettingSuggestion(action)) {
        continue;
      }
      items.add(new ListItem(addedActionItems == 0 ? ListItem.TYPE_SHADOW_TOP : ListItem.TYPE_SEPARATOR));
      items.add(newSuggestionItem(action));
      addedActionItems++;
    }
    if (addedActionItems > 0) {
      items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
    }

    items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
    items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT, R.id.btn_devices, R.drawable.baseline_devices_other_24, R.string.Devices));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));

    checkErrors(false);

    items.add(new ListItem(
      notificationErrorDescriptionRes != 0 ?
        ListItem.TYPE_VALUED_SETTING_COMPACT :
        ListItem.TYPE_SETTING,
      R.id.btn_notificationSettings,
      hasNotificationError ?
        R.drawable.baseline_notification_important_24 :
        R.drawable.baseline_notifications_24,
      R.string.Notifications
    ));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    if (BuildConfig.CALLS_AVAILABLE) {
      items.add(new ListItem(
        callErrorDescriptionRes != 0 ?
          ListItem.TYPE_VALUED_SETTING_COMPACT :
          ListItem.TYPE_SETTING,
        R.id.btn_callSettings,
        callErrorDescriptionRes != 0 ?
          R.drawable.baseline_call_alert_24 :
          R.drawable.baseline_call_settings_24,
        R.string.Calls
      ));
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    }
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_chatSettings, R.drawable.baseline_data_usage_24, R.string.DataSettings));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_privacySettings, R.drawable.baseline_lock_24, R.string.PrivacySettings));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_stickerSettingsAndEmoji, R.drawable.deproko_baseline_stickers_filled_24, R.string.StickersAndEmoji));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_themeSettings, R.drawable.baseline_palette_24, R.string.ThemeSettings));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_tweakSettings, R.drawable.baseline_extension_24, R.string.TweakSettings));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, MARUPX_SETTINGS_ID, R.drawable.baseline_extension_24, "MarupX Settings", false));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    if (Settings.instance().chatFoldersEnabled()) {
      items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_chatFolders, R.drawable.baseline_folder_copy_24, R.string.ChatFolders));
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    }
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_languageSettings, R.drawable.baseline_language_24, R.string.Language));
    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

    items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_help, R.drawable.baseline_live_help_24, R.string.AskAQuestion));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_faq, R.drawable.baseline_help_24, R.string.TelegramFAQ));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_privacyPolicy, R.drawable.baseline_policy_24, R.string.PrivacyPolicy));
    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

    items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
    AppInstallationUtil.DownloadUrl downloadUrl = AppUpdater.getDownloadUrl(null);
    @DrawableRes int downloadIconRes;
    @StringRes int downloadStringRes = R.string.CheckForUpdates;
    if (tdlib.hasUrgentInAppUpdate() && tdlib.isProduction()) {
      downloadIconRes = R.drawable.baseline_warning_24;
      downloadUrl = new AppInstallationUtil.DownloadUrl(downloadUrl.installerId, tdlib.tMeUrl(BuildConfig.TELEGRAM_UPDATES_CHANNEL));
    } else {
      switch (downloadUrl.installerId) {
        case AppInstallationUtil.InstallerId.UNKNOWN:
        case AppInstallationUtil.InstallerId.MEMU_EMULATOR: {
          if (!StringUtils.isEmpty(BuildConfig.GOOGLE_PLAY_URL)) {
            downloadUrl = new AppInstallationUtil.DownloadUrl(AppInstallationUtil.InstallerId.GOOGLE_PLAY, BuildConfig.GOOGLE_PLAY_URL);
            downloadIconRes = R.drawable.baseline_google_play_24;
            downloadStringRes = R.string.AppOnGooglePlay;
          } else {
            downloadIconRes = R.drawable.baseline_update_24;
          }
          break;
        }
        case AppInstallationUtil.InstallerId.GOOGLE_PLAY: {
          downloadIconRes = R.drawable.baseline_google_play_24;
          break;
        }
        case AppInstallationUtil.InstallerId.GALAXY_STORE: {
          downloadIconRes = R.drawable.baseline_galaxy_store_24;
          break;
        }
        case AppInstallationUtil.InstallerId.HUAWEI_APPGALLERY: {
          downloadIconRes = R.drawable.baseline_huawei_24;
          break;
        }
        case AppInstallationUtil.InstallerId.AMAZON_APPSTORE: {
          downloadIconRes = R.drawable.baseline_amazon_24;
          break;
        }
        default:
          throw new UnsupportedOperationException();
      }
    }
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_checkUpdates, downloadIconRes, downloadStringRes)
      .setData(downloadUrl));
    if (downloadUrl.installerId == AppInstallationUtil.InstallerId.GOOGLE_PLAY) {
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
      items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_subscribeToBeta, R.drawable.templarian_baseline_flask_24, R.string.SubscribeToBeta));
    }
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT, R.id.btn_sourceCode, R.drawable.baseline_github_24, R.string.ViewSourceCode));
    this.previousBuildInfo = Settings.instance().getPreviousBuildInformation();
    if (this.previousBuildInfo != null) {
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
      items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT, R.id.btn_sourceCodeChanges, R.drawable.baseline_code_24, R.string.ViewSourceCodeChanges));
    }
    AppBuildInfo currentBuildInfo = Settings.instance().getCurrentBuildInformation();
    if (!currentBuildInfo.getPullRequests().isEmpty()) {
      for (PullRequest pullRequest : currentBuildInfo.getPullRequests()) {
        String title = Lang.getString(R.string.PullRequestCommit, pullRequest.getId());
        if (!pullRequest.getCommitAuthor().isEmpty()) {
          title = Lang.getString(R.string.format_PRMadeBy, title, pullRequest.getCommitAuthor());
        }
        items.add(new ListItem(ListItem.TYPE_SEPARATOR));
        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT, R.id.btn_sourceCode, R.drawable.templarian_baseline_source_merge_24, title, false).setData(pullRequest));
      }
    }
    if (Config.SHOW_COPY_REPORT_DETAILS_IN_SETTINGS) {
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));
      items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT, R.id.btn_copyDebug, R.drawable.baseline_bug_report_24, R.string.CopyReportData));
    }
    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

    items.add(new ListItem(ListItem.TYPE_BUILD_NO, R.id.btn_build, 0, Lang.getAppBuildAndVersion(tdlib), false));

    processUserFull(tdlib.myUserFull());

    this.contentView.setAdapter(adapter);

    tdlib.cache().addMyUserListener(this);
    setMyUserId(tdlib.myUserId());
    tdlib.listeners().subscribeToConnectivityUpdates(this);
    tdlib.listeners().subscribeToSessionUpdates(this);
    tdlib.listeners().addOptionsListener(this);
    TGLegacyManager.instance().addEmojiListener(adapter);
    TdlibManager.instance().global().addTokenStateListener(this);
    TdlibManager.instance().global().addCallProblemsListener(this);

    loadActiveSessions();

    return contentView;
  }

  @Override
  public void onSessionListChanged (Tdlib tdlib, boolean isWeakGuess) {
    runOnUiThreadOptional(this::loadActiveSessions);
  }

  @Override
  public void onSessionCanAcceptCallsChanged (Tdlib tdlib, long sessionId, boolean canAcceptCalls) {
    runOnUiThreadOptional(() -> checkCallErrors(true));
  }

  @Override
  public void onCallProblemsChanged () {
    checkCallErrors(true);
  }

  private boolean loadingActiveSessions;
  private Tdlib.SessionsInfo sessions;

  private void loadActiveSessions () {
    if (loadingActiveSessions)
      return;
    loadingActiveSessions = true;
    tdlib.getSessions(false, sessionsInfo ->
      runOnUiThreadOptional(() -> {
        this.sessions = sessionsInfo;
        this.loadingActiveSessions = false;
        adapter.updateValuedSettingById(R.id.btn_devices);
        checkCallErrors(true);
        executeScheduledAnimation();
      })
    );
  }

  @Override
  public boolean needAsynchronousAnimation () {
    return sessions == null;
  }

  @Override
  public long getAsynchronousAnimationTimeout (boolean fastAnimation) {
    return 400l;
  }

  @Override
  public boolean onLongClick (View v) {
    final int viewId = v.getId();
    if (viewId == R.id.btn_build) {
      showBuildOptions(true);
      return true;
    }
    return false;
  }

  @Override
  protected void handleLanguageDirectionChange () {
    super.handleLanguageDirectionChange();
    for (int i = 0; i < textWrappers.size(); i++) {
      textWrappers.valueAt(i).setTextFlagEnabled(Text.FLAG_ALIGN_RIGHT, Lang.rtl());
      adapter.updateValuedSettingById(textWrappers.keyAt(i));
    }
  }

  @Override
  public void handleLanguagePackEvent (int event, int arg1) {
    if (adapter != null) {
      switch (event) {
        case Lang.EVENT_PACK_CHANGED:
          adapter.notifyAllStringsChanged();
          if (headerCell != null) {
            headerCell.setSubtitle(getSubtext());
          }
          break;
        case Lang.EVENT_DIRECTION_CHANGED:
          adapter.notifyAllStringsChanged();
          break;
        case Lang.EVENT_STRING_CHANGED:
          adapter.notifyStringChanged(arg1);
          break;
        case Lang.EVENT_DATE_FORMAT_CHANGED:
          // Nothing to change
          break;
      }
    }
  }

  private final SparseArrayCompat<TextWrapper> textWrappers = new SparseArrayCompat<>();
  private final SparseArrayCompat<TdApi.FormattedText> currentTexts = new SparseArrayCompat<>();

  private TextWrapper obtainWrapper (CharSequence text, int id) {
    return obtainWrapper(TD.toFormattedText(text, false), id);
  }

  private TextWrapper obtainWrapper (TdApi.FormattedText text, int id) {
    TextWrapper textWrapper = textWrappers.get(id);
    if (textWrapper == null || !Td.equalsTo(currentTexts.get(id), text)) {
      currentTexts.put(id, text);
      // TODO: custom emoji support
      textWrapper = new TextWrapper(tdlib, text, TGMessage.simpleTextStyleProvider(), TextColorSets.Regular.NORMAL, null, null);
      textWrapper.addTextFlags(Text.FLAG_CUSTOM_LONG_PRESS | (Lang.rtl() ? Text.FLAG_ALIGN_RIGHT : 0));
      textWrappers.put(id, textWrapper);
    }
    return textWrapper;
  }

  private @Nullable TdApi.UserFullInfo userFull;

  private void processUserFull (final TdApi.UserFullInfo userFull) {
    if (userFull == null) {
      return;
    }
    executeOnUiThreadOptional(() -> {
      this.userFull = userFull;
      checkBirthdate();
      setBio(userFull.bio);
    });
  }

  private static ListItem newBirthdateItem () {
    return new ListItem(ListItem.TYPE_INFO_SETTING, R.id.btn_birthdate, R.drawable.baseline_cake_variant_24, R.string.Birthdate).setContentStrings(R.string.LoadingInformation, R.string.SetBirthdate);
  }

  private static ListItem newSuggestionItem (TdApi.SuggestedAction action) {
    ListItem item;
    switch (action.getConstructor()) {
      case TdApi.SuggestedActionCheckPhoneNumber.CONSTRUCTOR:
        item = new ListItem(ListItem.TYPE_INFO_MULTILINE, R.id.btn_suggestion, R.drawable.baseline_sim_card_alert_24, R.string.ReminderCheckPhoneNumber);
        break;
      case TdApi.SuggestedActionCheckPassword.CONSTRUCTOR:
        item = new ListItem(ListItem.TYPE_INFO_MULTILINE, R.id.btn_suggestion, R.drawable.baseline_gpp_maybe_24, R.string.ReminderCheckTfaPassword);
        break;
      case TdApi.SuggestedActionSetBirthdate.CONSTRUCTOR:
        item = new ListItem(ListItem.TYPE_INFO_MULTILINE, R.id.btn_suggestion, R.drawable.baseline_cake_variant_24, R.string.ReminderSetBirthdate);
        break;
      case TdApi.SuggestedActionSetLoginEmailAddress.CONSTRUCTOR:
        item = new ListItem(ListItem.TYPE_INFO_MULTILINE, R.id.btn_suggestion, R.drawable.baseline_alternate_email_24, R.string.ReminderSetLoginEmail);
        break;
      default:
        Td.assertSuggestedAction_17e8d183();
        throw Td.unsupported(action);
    }
    item
      .setData(action)
      .setLongId(action.getConstructor());
    return item;
  }

  private void checkBirthdate () {
    int position = adapter.indexOfViewById(R.id.btn_birthdate);
    boolean hadBirthdate = position != -1;
    boolean hasBirthdate = userFull != null && userFull.birthdate != null;
    if (hadBirthdate != hasBirthdate) {
      if (hasBirthdate) {
        position = adapter.indexOfViewById(R.id.btn_phone);
        adapter.addItems(position + 1,
          new ListItem(ListItem.TYPE_SEPARATOR),
          newBirthdateItem()
        );
      } else {
        adapter.removeRange(position - 1, 2);
      }
    } else if (hasBirthdate) {
      adapter.updateValuedSettingByPosition(position);
    }
  }

  private void setBio (@Nullable TdApi.FormattedText about) {
    if (about == null) {
      about = new TdApi.FormattedText("", new TdApi.TextEntity[0]);
    }
    if (this.about == null || !Td.equalsTo(this.about, about)) {
      this.about = about;
      adapter.updateValuedSettingById(R.id.btn_bio);
    }
  }

  @Override
  public void onSuggestedActionsChanged (TdApi.SuggestedAction[] addedActions, TdApi.SuggestedAction[] removedActions) {
    executeOnUiThreadOptional(() -> {
      for (TdApi.SuggestedAction action : addedActions) {
        addSuggestionToList(action);
      }
      for (TdApi.SuggestedAction action : removedActions) {
        removeSuggestionFromList(action);
      }
    });
  }

  @Override
  public void destroy () {
    super.destroy();
    tdlib.cache().removeMyUserListener(this);
    setMyUserId(0);
    tdlib.listeners().unsubscribeFromConnectivityUpdates(this);
    tdlib.listeners().unsubscribeFromStickerUpdates(this);
    tdlib.listeners().unsubscribeFromSessionUpdates(this);
    tdlib.listeners().removeOptionListener(this);
    TGLegacyManager.instance().removeEmojiListener(adapter);
    TdlibManager.instance().global().removeTokenStateListener(this);
    TdlibManager.instance().global().removeCallProblemsListener(this);
    headerCell.performDestroy();
  }

  private void updateHeader () {
    TdApi.User user = tdlib.myUser();
    if (headerCell != null) {
      long chatId = user != null ? ChatId.fromUserId(user.id) : 0;
      headerCell.getAvatarReceiver().requestUser(tdlib, tdlib.myUserId(), AvatarReceiver.Options.FULL_SIZE);
      headerCell.setText(user != null ? TD.getUserName(user) : Lang.getString(R.string.LoadingUser), getSubtext());
      headerCell.setEmojiStatus(user);
      headerCell.setAllowTitleClick(chatId);
      headerCell.invalidate();
    }
  }

  private String getSubtext () {
    if (tdlib.isConnected()) {
      return Lang.lowercase(Lang.getString(tdlib.myUser() != null ? R.string.status_Online : R.string.network_Connecting));
    } else {
      return Lang.lowercase(tdlib.connectionStateText());
    }
  }

  // Callbacks

  private long myUserId;

  private void setMyUserId (long myUserId) {
    long oldMyUserId = this.myUserId;
    if (oldMyUserId != myUserId) {
      this.myUserId = myUserId;
      if (oldMyUserId != 0) {
        tdlib.cache().removeUserDataListener(oldMyUserId, this);
      }
      if (myUserId != 0) {
        tdlib.cache().addUserDataListener(myUserId, this);
      }
    }
  }

  @Override
  public void onUserFullUpdated (long userId, TdApi.UserFullInfo userFull) {
    runOnUiThreadOptional(() -> {
      if (myUserId == userId) {
        processUserFull(userFull);
      }
    });
  }

  @Override
  public void onMyUserUpdated (final TdApi.User myUser) {
    if (myUser == null) { // Ignoring log-out update
      return;
    }
    runOnUiThreadOptional(() -> {
      setMyUserId(myUser.id);
      updateHeader();
      if (setUsername(myUser)) {
        adapter.updateValuedSettingById(R.id.btn_username);
      }
      if (setPhoneNumber(myUser)) {
        adapter.updateValuedSettingById(R.id.btn_phone);
        adapter.updateValuedSettingById(R.id.btn_changePhoneNumber);
      }
    });
  }

  @Override
  public void onMyUserBioUpdated (@Nullable TdApi.FormattedText newBio) {
    setBio(newBio);
  }

  private @Nullable TdApi.Usernames myUsernames;
  private String myPhone, originalPhoneNumber;
  private @Nullable TdApi.FormattedText about;

  private void initMyUser () {
    TdApi.User user = tdlib.myUser();
    setUsername(user);
    setPhoneNumber(user);
  }

  private boolean setUsername (@Nullable TdApi.User myUser) {
    TdApi.Usernames usernames = myUser != null ? myUser.usernames : null;
    if (myUser != null && usernames == null) {
      usernames = new TdApi.Usernames(new String[0], new String[0], "", new String[0], "");
    }
    if ((myUsernames == null && usernames != null) || (myUsernames != null && !Td.equalsTo(myUsernames, usernames))) {
      this.myUsernames = usernames;
      return true;
    }
    return false;
  }

  private boolean setPhoneNumber (@Nullable TdApi.User user) {
    String displayPhoneNumber;
    if (user != null) {
      displayPhoneNumber = originalPhoneNumber = Strings.formatPhone(user.phoneNumber);
      if (Settings.instance().needHidePhoneNumber()) {
        displayPhoneNumber = Strings.replaceNumbers(displayPhoneNumber);
      }
    } else {
      displayPhoneNumber = Lang.getString(R.string.LoadingPhone);
      originalPhoneNumber = null;
    }
    if (!StringUtils.equalsOrBothEmpty(myPhone, displayPhoneNumber)) {
      this.myPhone = displayPhoneNumber;
      return true;
    }
    return false;
  }

  @Override
  public void onConnectionDisplayStatusChanged () {
    runOnUiThreadOptional(() -> {
      if (headerCell != null) {
        headerCell.setSubtitle(getSubtext());
      }
    });
  }

  @Override
  public void performComplexPhotoOpen () {
    TdApi.User user = tdlib.myUser();
    if (user != null) {
      changeProfilePhoto();
    }
  }

  @Override
  public void onSendVideo (ImageGalleryFile file, boolean isFirst) { }

  @Override
  public void onSendPhoto (ImageGalleryFile file, boolean isFirst) {
    
  }

  private void openInstallerPage (@Nullable AppInstallationUtil.DownloadUrl downloadUrl) {
    String url = downloadUrl != null ? downloadUrl.url : BuildConfig.DOWNLOAD_URL;
    tdlib.ui().openUrl(this, url, new TdlibUi.UrlOpenParameters().disableInstantView());
  }

  @Retention(RetentionPolicy.SOURCE)
  @IntDef({
    SourceCodeType.TELEGRAM_X,
    SourceCodeType.TDLIB,
    SourceCodeType.TGCALLS,
    SourceCodeType.WEBRTC,
    SourceCodeType.FFMPEG,
    SourceCodeType.WEBP,
    SourceCodeType.OPENSSL
  })
  private @interface SourceCodeType {
    int TELEGRAM_X = 0, TDLIB = 1, TGCALLS = 2, WEBRTC = 3, FFMPEG = 4, WEBP = 5, OPENSSL = 6;
  }

  private void viewSourceCode (@SourceCodeType int sourceCodeType) {
    String url;
    switch (sourceCodeType) {
      case SourceCodeType.TELEGRAM_X: {
        AppBuildInfo appBuildInfo = Settings.instance().getCurrentBuildInformation();
        url = appBuildInfo.commitUrl();
        break;
      }
      case SourceCodeType.TDLIB: {
        String tdlibCommitHash = Td.tdlibCommitHashFull();
        url = AppBuildInfo.tdlibCommitUrl(tdlibCommitHash);
        break;
      }
      case SourceCodeType.TGCALLS:
        url = BuildConfig.TGCALLS_COMMIT_URL;
        break;
      case SourceCodeType.WEBRTC:
        url = BuildConfig.WEBRTC_COMMIT_URL;
        break;
      case SourceCodeType.FFMPEG:
        url = BuildConfig.FFMPEG_COMMIT_URL;
        break;
      case SourceCodeType.WEBP:
        url = BuildConfig.WEBP_COMMIT_URL;
        break;
      case SourceCodeType.OPENSSL:
        url = BuildConfig.OPENSSL_COMMIT_URL;
        break;
      default:
        throw new IllegalArgumentException(Integer.toString(sourceCodeType));
    }
    if (!StringUtils.isEmpty(url)) {
      tdlib.ui().openUrl(this,
        url,
        new TdlibUi.UrlOpenParameters().disableInstantView()
      );
    }
  }

  private boolean marupxNativeFlag (int option) {
    switch (option) {
      case 0: return Settings.instance().useSystemEmoji();
      case 1: return Settings.instance().getBigReactionsInChats();
      case 2: return Settings.instance().getBigReactionsInChannels();
      case 3: return Settings.instance().preferVideoMode();
      default: return false;
    }
  }

  private void showMarupXBookmarks (android.content.Context ctx) {
    final long owner = tdlib.myUserId();
    final java.util.List<String> entries = MarupXBookmarks.list(ctx, owner);
    if (entries.isEmpty()) {
      new android.app.AlertDialog.Builder(ctx).setTitle("Message bookmarks")
        .setMessage("No local bookmarks yet. Add one from a message menu.").setPositiveButton("OK", null).show();
      return;
    }
    String[] labels = new String[entries.size()];
    for (int i = 0; i < entries.size(); i++) {
      long[] ids = MarupXBookmarks.parse(entries.get(i));
      TdApi.Chat chat = tdlib.chat(ids[0]);
      labels[i] = (chat != null ? chat.title : "Chat " + ids[0]) + " · " + ids[1];
    }
    new android.app.AlertDialog.Builder(ctx).setTitle("Message bookmarks").setItems(labels, (d, index) -> {
      String entry = entries.get(index);
      long[] ids = MarupXBookmarks.parse(entry);
      new android.app.AlertDialog.Builder(ctx).setTitle(labels[index])
        .setItems(new String[] {"Open message", "Remove bookmark"}, (d2, action) -> {
          if (owner != tdlib.myUserId()) return;
          if (action == 0) {
            org.thunderdog.challegram.telegram.TdlibUi.ChatOpenParameters params =
              new org.thunderdog.challegram.telegram.TdlibUi.ChatOpenParameters().keepStack()
                .highlightMessage(new tgx.td.MessageId(ids[0], ids[1]));
            tdlib.ui().openChat(this, ids[0], params);
          } else {
            MarupXBookmarks.remove(ctx, owner, entry);
          }
        }).show();
    }).setNegativeButton("Close", null).show();
  }

  private void showMarupXGlobalSearch(android.content.Context ctx, android.app.Dialog parent, boolean gifs) {
    android.widget.LinearLayout layout = new android.widget.LinearLayout(ctx);
    layout.setOrientation(android.widget.LinearLayout.VERTICAL);
    android.widget.EditText query = new android.widget.EditText(ctx);
    query.setSingleLine(true);
    query.setHint("Search text or caption");
    layout.addView(query);
    android.widget.Spinner filter = new android.widget.Spinner(ctx);
    String[] names = {"All messages", "Photos", "Videos", "Documents", "Music", "Voice notes", "GIFs"};
    TdApi.SearchMessagesFilter[] filters = {null, new TdApi.SearchMessagesFilterPhoto(), new TdApi.SearchMessagesFilterVideo(), new TdApi.SearchMessagesFilterDocument(), new TdApi.SearchMessagesFilterAudio(), new TdApi.SearchMessagesFilterVoiceNote(), new TdApi.SearchMessagesFilterAnimation()};
    android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names);
    filter.setAdapter(adapter);
    filter.setSelection(gifs ? 6 : 0);
    filter.setEnabled(!gifs);
    layout.addView(filter);
    new android.app.AlertDialog.Builder(ctx).setTitle(gifs ? "GIFs in your chats" : "Advanced global search")
      .setView(layout).setNegativeButton("Cancel", null).setPositiveButton("Search", (d,w) -> {
        String q = query.getText().toString().trim();
        TdApi.SearchMessagesFilter selected = filters[filter.getSelectedItemPosition()];
        if (q.isEmpty() && selected == null) {
          android.widget.Toast.makeText(ctx, "Enter text or select a media filter.", android.widget.Toast.LENGTH_SHORT).show();
          return;
        }
        searchMarupXGlobalPage(ctx, parent, q, selected, null, tdlib.myUserId());
      }).show();
  }

  private void searchMarupXGlobalPage(android.content.Context ctx, android.app.Dialog parent, String query, TdApi.SearchMessagesFilter filter, String offset, long owner) {
    tdlib.send(new TdApi.SearchMessages(null, query, offset, 30, filter, null, 0, 0), (TdApi.FoundMessages found, TdApi.Error error) -> tdlib.ui().post(() -> {
      if (isDestroyed() || !parent.isShowing() || owner != tdlib.myUserId()) return;
      if (error != null || found == null) {
        new android.app.AlertDialog.Builder(ctx).setTitle("Search failed").setMessage(error != null ? error.message : "No response").setPositiveButton("OK", null).show();
        return;
      }
      java.util.ArrayList<TdApi.Message> messages = new java.util.ArrayList<>();
      java.util.ArrayList<String> labels = new java.util.ArrayList<>();
      for (TdApi.Message message : found.messages) {
        TdApi.Chat chat = tdlib.chat(message.chatId);
        if (chat == null || chat.type instanceof TdApi.ChatTypeSecret) continue;
        String snippet = message.content instanceof TdApi.MessageText ? ((TdApi.MessageText) message.content).text.text :
          message.content instanceof TdApi.MessageAnimation ? ((TdApi.MessageAnimation) message.content).caption.text : "Media / message";
        if (snippet.length() > 160) snippet = snippet.substring(0,160) + "…";
        messages.add(message);
        labels.add(chat.title + "\n" + snippet);
      }
      boolean more = found.nextOffset != null && !found.nextOffset.isEmpty() && !found.nextOffset.equals(offset);
      if (more) labels.add("Load next page ›");
      android.app.AlertDialog.Builder results = new android.app.AlertDialog.Builder(ctx).setTitle("Search results").setNegativeButton("Close", null);
      if (labels.isEmpty()) results.setMessage("No results.");
      else results.setItems(labels.toArray(new String[0]), (d,w) -> {
        if (owner != tdlib.myUserId() || isDestroyed()) return;
        if (w == messages.size() && more) {
          searchMarupXGlobalPage(ctx, parent, query, filter, found.nextOffset, owner);
        } else if (w < messages.size()) {
          TdApi.Message message = messages.get(w);
          parent.dismiss();
          tdlib.ui().openChat(this, message.chatId, new TdlibUi.ChatOpenParameters().keepStack()
            .highlightMessage(new tgx.td.MessageId(message.chatId, message.id)));
        }
      });
      results.show();
    }));
  }

  // Back up only explicit booleans; never accounts, sessions, messages, notes or scripts.
  private static final String[] MARUPX_BACKUP_KEYS = {
    "chat_preview_privacy", "ghost_hide_typing", "ghost_hide_online", "ghost_hide_reads", "show_peer_ids", "ghost_hide_all_activity", "ghost_hide_sticker_activity",
    "silent_send_default", "hide_reaction_shortcut", "ghost_hide_reads_groups", "ghost_hide_reads_channels",
    "message_select_text", "message_hide_share", "message_hide_translate", "message_group_tools",
    "message_hide_reply", "message_hide_link", "message_hide_pin", "message_hide_edit",
    "message_details", "message_bookmarks", "composer_hide_camera", "composer_hide_scheduled",
    "composer_hide_bot_commands", "message_hide_thread", "message_hide_stats", "message_hide_sticker_set",
    "message_hide_download", "message_local_notes", "message_read_until", "message_repeat_draft", "message_copy_ids"
  };

  private void showMarupXBackup (View view, android.app.Dialog parent, boolean importing) {
    android.content.Context ctx = view.getContext();
    android.content.SharedPreferences prefs = ctx.getSharedPreferences("marupx_settings", android.content.Context.MODE_PRIVATE);
    android.widget.EditText input = new android.widget.EditText(ctx);
    input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setMinLines(6);
    input.setMaxLines(12);
    input.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(8192)});
    if (!importing) {
      try {
        org.json.JSONObject data = new org.json.JSONObject();
        java.util.Map<String,?> all = prefs.getAll();
        for (String key : MARUPX_BACKUP_KEYS) {
          Object value = all.get(key);
          if (value instanceof Boolean) data.put(key, value);
        }
        String raw = new org.json.JSONObject().put("version",1).put("preferences",data).toString(2);
        input.setText(raw);
        input.setFocusable(false);
        new android.app.AlertDialog.Builder(ctx).setTitle("Export MarupX preferences")
          .setMessage("Only local MarupX preferences. Native Telegram X settings, account data, messages, notes and plugins are excluded.")
          .setView(input).setNegativeButton("Close",null)
          .setPositiveButton("Copy", (d,w) -> UI.copyText(raw, R.string.CopiedText)).show();
      } catch (org.json.JSONException e) {
        android.widget.Toast.makeText(ctx, "Could not export settings.", android.widget.Toast.LENGTH_SHORT).show();
      }
      return;
    }
    input.setHint("Paste MarupX preferences JSON");
    android.app.AlertDialog editor = new android.app.AlertDialog.Builder(ctx).setTitle("Import preferences")
      .setMessage("Only explicitly supported boolean preferences are accepted. Existing values not included remain unchanged.")
      .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Review",null).create();
    editor.setOnShowListener(d -> editor.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
      try {
        org.json.JSONObject root = new org.json.JSONObject(input.getText().toString());
        if (!(root.opt("version") instanceof Integer) || root.optInt("version") != 1) throw new org.json.JSONException("Unsupported version.");
        org.json.JSONObject data = root.getJSONObject("preferences");
        java.util.HashSet<String> allowed = new java.util.HashSet<>(java.util.Arrays.asList(MARUPX_BACKUP_KEYS));
        final java.util.LinkedHashMap<String,Boolean> updates = new java.util.LinkedHashMap<>();
        java.util.Iterator<String> names = data.keys();
        while (names.hasNext()) {
          String key = names.next();
          Object value = data.get(key);
          if (!allowed.contains(key) || !(value instanceof Boolean)) throw new org.json.JSONException("Invalid preference: " + key);
          updates.put(key, (Boolean)value);
        }
        if (updates.isEmpty()) throw new org.json.JSONException("No preferences in backup.");
        StringBuilder review = new StringBuilder();
        for (java.util.Map.Entry<String,Boolean> e : updates.entrySet()) review.append(e.getKey()).append(" = ").append(e.getValue()).append('\n');
        new android.app.AlertDialog.Builder(ctx).setTitle("Apply " + updates.size() + " preferences? (risk)")
          .setMessage("Privacy preferences may change. Review:\n\n" + review)
          .setNegativeButton("Cancel",null).setPositiveButton("Apply", (confirm,w) -> {
            android.content.SharedPreferences.Editor writer = prefs.edit();
            for (java.util.Map.Entry<String,Boolean> e : updates.entrySet()) writer.putBoolean(e.getKey(),e.getValue());
            writer.apply();
            if (updates.containsKey("ghost_hide_online")) tdlib.refreshMarupXOnline();
            if (updates.containsKey("chat_preview_privacy") && android.os.Build.VERSION.SDK_INT >= 33 && context instanceof android.app.Activity)
              ((android.app.Activity) context).setRecentsScreenshotEnabled(!updates.get("chat_preview_privacy"));
            editor.dismiss();
            parent.dismiss();
            showMarupXSettings(view,12);
          }).show();
      } catch (org.json.JSONException e) { input.setError(e.getMessage()); }
    }));
    editor.show();
  }

  private static final int MARUPX_SETTINGS_ID = View.generateViewId();

  private void showMarupXSettings (View view) {
    showMarupXSettings(view, -1);
  }

  private static android.graphics.drawable.Drawable marupxRowIcon (android.content.Context ctx, int resource) {
    final int size = Math.round(22f * ctx.getResources().getDisplayMetrics().density);
    android.graphics.drawable.Drawable icon = new android.graphics.drawable.Drawable() {
      private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
      @Override public void draw(android.graphics.Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        paint.setColor(0xffaab4bc);
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f);
        paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        if (resource == android.R.drawable.ic_menu_search) {
          canvas.drawCircle(10, 10, 6, paint); canvas.drawLine(14.5f, 14.5f, 20, 20, paint);
        } else if (resource == android.R.drawable.ic_lock_lock) {
          canvas.drawRoundRect(5, 10, 19, 21, 3, 3, paint);
          canvas.drawArc(8, 3, 16, 15, 180, 180, false, paint);
        } else if (resource == android.R.drawable.ic_menu_view) {
          android.graphics.Path p = new android.graphics.Path();
          p.moveTo(2, 12); p.quadTo(12, -1, 22, 12); p.quadTo(12, 25, 2, 12);
          canvas.drawPath(p, paint); canvas.drawCircle(12, 12, 3, paint);
        } else if (resource == android.R.drawable.ic_menu_camera) {
          canvas.drawRoundRect(3, 5, 21, 19, 3, 3, paint); canvas.drawCircle(12, 12, 4, paint);
        } else if (resource == android.R.drawable.ic_menu_myplaces) {
          canvas.drawCircle(12, 7, 4, paint); canvas.drawArc(4, 13, 20, 25, 180, 180, false, paint);
        } else if (resource == android.R.drawable.ic_menu_send) {
          android.graphics.Path p = new android.graphics.Path();
          p.moveTo(3, 4); p.lineTo(21, 12); p.lineTo(3, 20); p.lineTo(7, 12); p.close();
          canvas.drawPath(p, paint); canvas.drawLine(7, 12, 21, 12, paint);
        } else if (resource == android.R.drawable.ic_menu_edit) {
          canvas.drawLine(4, 20, 8, 19, paint); canvas.drawLine(8, 19, 20, 7, paint);
          canvas.drawLine(20, 7, 17, 4, paint); canvas.drawLine(17, 4, 5, 16, paint); canvas.drawLine(5, 16, 4, 20, paint);
        } else if (resource == android.R.drawable.ic_menu_manage || resource == android.R.drawable.ic_menu_preferences) {
          for (int i = 0; i < 3; i++) {
            float y = 5 + i * 7, x = i == 1 ? 15 : 9;
            canvas.drawLine(3, y, x - 2, y, paint); canvas.drawCircle(x, y, 2, paint); canvas.drawLine(x + 2, y, 21, y, paint);
          }
        } else if (resource == android.R.drawable.ic_menu_call) {
          android.graphics.Path p = new android.graphics.Path();
          p.moveTo(5, 3); p.lineTo(9, 7); p.lineTo(7, 10); p.quadTo(10, 15, 14, 17); p.lineTo(17, 14); p.lineTo(21, 18); p.quadTo(19, 23, 14, 21); p.quadTo(3, 16, 3, 7); p.close(); canvas.drawPath(p, paint);
        } else if (resource == android.R.drawable.ic_menu_sort_by_size) {
          canvas.drawCircle(9, 7, 3, paint); canvas.drawCircle(17, 8, 2.5f, paint);
          canvas.drawArc(2, 13, 16, 25, 180, 180, false, paint); canvas.drawArc(14, 14, 23, 24, 180, 180, false, paint);
        } else if (resource == android.R.drawable.ic_menu_more) {
          canvas.drawCircle(5, 12, 1, paint); canvas.drawCircle(12, 12, 1, paint); canvas.drawCircle(19, 12, 1, paint);
        } else if (resource == android.R.drawable.ic_menu_save) {
          canvas.drawRoundRect(3, 3, 21, 21, 2, 2, paint); canvas.drawRect(7, 3, 17, 9, paint); canvas.drawRect(7, 14, 17, 21, paint);
        } else if (resource == android.R.drawable.ic_menu_gallery) {
          canvas.drawRoundRect(3, 4, 21, 20, 2, 2, paint); canvas.drawCircle(8, 9, 2, paint);
          canvas.drawLine(4, 18, 12, 11, paint); canvas.drawLine(12, 11, 20, 18, paint);
        } else {
          canvas.drawRoundRect(3, 4, 21, 20, 4, 4, paint);
          for (int i = 0; i < 3; i++) {
            float y = 8 + i * 4;
            canvas.drawLine(7, y, 17, y, paint);
          }
        }
        canvas.restore();
      }
      @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
      @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
      @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    };
    icon.setBounds(0, 0, size, size);
    return icon;
  }

  private static void animateMarupXSwitch (android.widget.Switch toggle) {
    if (Settings.instance().needReduceMotion()) return;
    toggle.animate().cancel();
    toggle.setAlpha(0.78f);
    toggle.animate().alpha(1f).setDuration(150L).start();
  }

  private static void styleMarupXMenuRow (android.widget.Button button, float density) {
    button.setAllCaps(false);
    button.setTextSize(15f);
    button.setTypeface(android.graphics.Typeface.DEFAULT);
    button.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
    button.setMinHeight(Math.round(48f * density));
    button.setMinimumHeight(Math.round(48f * density));
    button.setPadding(Math.round(16f * density), 0, Math.round(16f * density), 0);
    button.setStateListAnimator(null);
    button.setElevation(0f);
    button.setBackground(new android.graphics.drawable.RippleDrawable(
      android.content.res.ColorStateList.valueOf(0x2232fce2),
      new android.graphics.drawable.ColorDrawable(0xb3111416),
      new android.graphics.drawable.ColorDrawable(android.graphics.Color.WHITE)));
  }

  private static void addMarupXSection (android.widget.LinearLayout panel, String label, float density) {
    android.widget.TextView title = new android.widget.TextView(panel.getContext());
    title.setText(label);
    title.setBackgroundColor(0xb3111416);
    title.setTextColor(0xff9aa7ad);
    title.setTextSize(12f);
    title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
    title.setLetterSpacing(0.06f);
    title.setPadding(Math.round(16f * density), Math.round(20f * density), Math.round(16f * density), Math.round(8f * density));
    panel.addView(title);
  }

  private static void addMarupXMenuDivider (android.widget.LinearLayout panel, float density) {
    android.view.View divider = new android.view.View(panel.getContext());
    divider.setBackgroundColor(0xff08090a);
    panel.addView(divider, new android.widget.LinearLayout.LayoutParams(
      android.view.ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(density * 0.5f))));
  }

  private static void showMarupXMenuPreferences (android.content.Context ctx, Runnable refresh) {
    android.content.SharedPreferences prefs = ctx.getSharedPreferences("marupx_menu_ui", android.content.Context.MODE_PRIVATE);
    String[] labels = {"AMOLED black menu", "Compact menu rows", "Larger menu text", "Sort categories alphabetically"};
    String[] keys = {"amoled", "compact", "large_text", "alphabetical"};
    boolean[] values = new boolean[keys.length];
    for (int i = 0; i < keys.length; i++) values[i] = prefs.getBoolean(keys[i], i == 0 || i == 1);
    float density = ctx.getResources().getDisplayMetrics().density;
    int pad = Math.round(16f * density);
    android.app.Dialog dialog = new android.app.Dialog(ctx);
    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    android.widget.LinearLayout panel = new android.widget.LinearLayout(ctx);
    panel.setOrientation(android.widget.LinearLayout.VERTICAL);
    panel.setPadding(pad, pad, pad, pad);
    panel.setBackgroundColor(0xff08090a);
    addMarupXSection(panel, "MENU APPEARANCE", density);
    for (int i = 0; i < keys.length; i++) {
      final int index = i;
      android.widget.Switch toggle = new android.widget.Switch(ctx);
      toggle.setText(labels[i]);
      toggle.setTextColor(0xfff0f8ff);
      toggle.setTextSize(15f);
      toggle.setMinHeight(Math.round(52f * density));
      toggle.setChecked(values[i]);
      toggle.setThumbTintList(new android.content.res.ColorStateList(
        new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
        new int[] {org.thunderdog.challegram.theme.MarupXGlass.accent(), 0xffa0a5aa}));
      toggle.setOnCheckedChangeListener((button, checked) -> {
        values[index] = checked;
        animateMarupXSwitch(toggle);
      });
      panel.addView(toggle);
    }
    android.widget.Button apply = new android.widget.Button(ctx);
    apply.setText("Apply");
    apply.setTextColor(0xff32fce2);
    styleMarupXMenuRow(apply, density);
    apply.setOnClickListener(v -> {
      android.content.SharedPreferences.Editor editor = prefs.edit();
      for (int i = 0; i < keys.length; i++) editor.putBoolean(keys[i], values[i]);
      editor.apply();
      dialog.dismiss();
      refresh.run();
    });
    panel.addView(apply);
    android.widget.Button cancel = new android.widget.Button(ctx);
    cancel.setText("Cancel");
    cancel.setTextColor(0xffaab4bc);
    styleMarupXMenuRow(cancel, density);
    cancel.setOnClickListener(v -> dialog.dismiss());
    panel.addView(cancel);
    android.widget.ScrollView scroll = new android.widget.ScrollView(ctx);
    scroll.addView(panel);
    dialog.setContentView(scroll);
    dialog.show();
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xff08090a));
      dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
    }
  }

  private void showMarupXSettings (View view, int category) {
    final String[] categories = {"Privacy & Security", "Ghost Mode", "Chats & Gestures", "Media & Downloads", "Appearance", "Performance", "Profile", "Camera", "Calls & Browser", "Message Tools", "Groups & Forums", "Message Box Buttons", "Backup & Restore"};
    final int[] categoryIcons = {android.R.drawable.ic_lock_lock, android.R.drawable.ic_menu_view, android.R.drawable.ic_menu_send, android.R.drawable.ic_menu_gallery, android.R.drawable.ic_menu_edit, android.R.drawable.ic_menu_manage, android.R.drawable.ic_menu_myplaces, android.R.drawable.ic_menu_camera, android.R.drawable.ic_menu_call, android.R.drawable.ic_menu_agenda, android.R.drawable.ic_menu_sort_by_size, android.R.drawable.ic_menu_more, android.R.drawable.ic_menu_save};
    final int[] categoryIds = {0, 1, 1, 1, 5, 6, 6, 2, 4, 3, 2, 2, 2, 3, 3, 3, 4, 2, 2, 2, 2, 7, 3, 4, 8, 8, 8, 7, 1, 1, 9, 9, 9, 10, 9, 9, 9, 9, 9, 9, 11, 11, 11, 9, 9, 9, 9, 10, 1, 9, 9};
    android.content.Context ctx = view.getContext();
    android.content.SharedPreferences prefs = ctx.getSharedPreferences("marupx_settings", android.content.Context.MODE_PRIVATE);
    final float density = ctx.getResources().getDisplayMetrics().density;
    final int pad = Math.round(14f * density);
    final android.content.SharedPreferences menuPrefs = ctx.getSharedPreferences("marupx_menu_ui", android.content.Context.MODE_PRIVATE);
    final boolean compactMenu = menuPrefs.getBoolean("compact", true);
    final boolean largeMenuText = menuPrefs.getBoolean("large_text", false);
    android.app.Dialog dialog = new android.app.Dialog(ctx);
    android.widget.ScrollView scroll = new android.widget.ScrollView(ctx);
    android.widget.LinearLayout panel = new android.widget.LinearLayout(ctx);
    panel.setOrientation(android.widget.LinearLayout.VERTICAL);
    panel.setFocusableInTouchMode(true);
    panel.setPadding(0, 0, 0, pad);
    android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable();
    surface.setColor(menuPrefs.getBoolean("amoled", true) ? 0xff000000 : 0xff101416);
    surface.setCornerRadius(0f);
    scroll.setBackground(surface);
    scroll.setFillViewport(true);
    scroll.setVerticalScrollBarEnabled(false);
    scroll.addView(panel);

    android.widget.TextView heading = new android.widget.TextView(ctx);
    heading.setText(category < 0 ? "MarupX" : categories[category]);
    heading.setTextColor(0xfff0f8ff);
    heading.setTextSize(20f);
    heading.setPadding(pad, pad, pad, pad * 2);
    heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    android.widget.LinearLayout page = new android.widget.LinearLayout(ctx);
    page.setOrientation(android.widget.LinearLayout.VERTICAL);
    page.setBackgroundColor(0xff08090a);
    android.widget.LinearLayout toolbar = new android.widget.LinearLayout(ctx);
    toolbar.setGravity(android.view.Gravity.CENTER_VERTICAL);
    toolbar.setBackgroundColor(0xff111416);
    android.widget.Button back = new android.widget.Button(ctx);
    back.setText("←");
    back.setTextSize(32f);
    back.setTextColor(0xfff0f8ff);
    back.setContentDescription("Back");
    back.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    back.setOnClickListener(v -> { dialog.dismiss(); if (category >= 0) showMarupXSettings(view, -1); });
    toolbar.addView(back, new android.widget.LinearLayout.LayoutParams(Math.round(56f * density), Math.round(56f * density)));
    heading.setPadding(0, 0, pad, 0);
    toolbar.addView(heading, new android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    page.addView(toolbar, new android.widget.LinearLayout.LayoutParams(-1, Math.round(56f * density)));
    page.addView(scroll, new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
    android.widget.FrameLayout artworkPage = new android.widget.FrameLayout(ctx);
    artworkPage.setBackgroundColor(0xff08090a);
    MarupXLoginArtwork.apply(artworkPage);
    page.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    artworkPage.addView(page, new android.widget.FrameLayout.LayoutParams(-1, -1));
    if (category < 0) {
      android.widget.TextView subtitle = new android.widget.TextView(ctx);
      subtitle.setText("Make Telegram yours");
      subtitle.setBackgroundColor(0xb3111416);
      subtitle.setTextSize(14f);
      subtitle.setTextColor(0xff9aa7ad);
      subtitle.setPadding(pad, 0, pad, pad);
      panel.addView(subtitle);
    }

    String[] labels = {"Protect recent app preview (Android 13+)", "Hide typing", "Hide online status", "Suppress automatic reads · private chats", "Performance · reduce animations", "Show user and chat IDs", "Mask my phone number", "Quick translation", "Large emoji", "Autoplay GIFs", "Send messages with Enter", "Hide keyboard on chat scroll", "Preview chats on long press", "Group media into albums", "Remember album preference", "Separate media tab", "Follow system chat font scale", "Send silently by default", "Hide unread reaction shortcut", "Swipe to share", "Swipe to reply", "Start video messages with rear camera", "Save edited media to gallery", "Use system fonts (restart required)", "Confirm outgoing calls", "Custom vibrations", "Open links in app browser", "High quality video messages", "Suppress automatic reads · groups", "Suppress automatic reads · channels", "Select part of message text", "Hide Share action", "Hide Translate action", "Group profile & forum topic shortcuts", "Hide Reply action", "Hide Copy link action", "Hide Pin / Unpin action", "Hide Edit action", "Message details", "Local message bookmarks", "Hide camera shortcut", "Hide scheduled messages shortcut", "Hide bot commands shortcut", "Hide View replies / thread action", "Hide message statistics action", "Hide Open sticker set action", "Hide Save file / GIF action", "Enable local chat notes", "Read up to selected message (risk)", "Reuse text as draft", "Copy message and chat IDs"};
    String[] keys = {"chat_preview_privacy", "ghost_hide_typing", "ghost_hide_online", "ghost_hide_reads"};
    android.content.res.ColorStateList tint = new android.content.res.ColorStateList(
      new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
      new int[] {org.thunderdog.challegram.theme.MarupXGlass.accent(), 0xffa0a5aa});
    if (category < 0) {
      android.widget.EditText search = new android.widget.EditText(ctx);
      search.setSingleLine(true);
      search.setTextSize(15f);
      search.setTextColor(0xfff0f8ff);
      search.setHintTextColor(0xff9aa7ad);
      search.setHint("Search settings");
      search.setContentDescription("Search MarupX settings");
      search.setCompoundDrawablesRelative(marupxRowIcon(ctx, android.R.drawable.ic_menu_search), null, null, null);
      search.setCompoundDrawablePadding(pad);
      search.setPadding(pad, pad, pad, pad);
      android.graphics.drawable.GradientDrawable searchSurface = org.thunderdog.challegram.theme.MarupXGlass.surface(density, 18f, true);
      search.setBackground(searchSurface);
      panel.addView(search);
      android.widget.LinearLayout results = new android.widget.LinearLayout(ctx);
      results.setOrientation(android.widget.LinearLayout.VERTICAL);
      results.setVisibility(android.view.View.GONE);
      panel.addView(results);
      search.addTextChangedListener(new android.text.TextWatcher() {
        public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
        public void onTextChanged(CharSequence text, int start, int before, int count) {
          String q = text.toString().trim().toLowerCase(java.util.Locale.ROOT);
          results.removeAllViews();
          results.setVisibility(q.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
          if (q.isEmpty()) return;
          java.util.ArrayList<String> names = new java.util.ArrayList<>();
          java.util.ArrayList<Integer> destinations = new java.util.ArrayList<>();
          for (int i = 0; i < categories.length; i++) {
            if (categories[i].toLowerCase(java.util.Locale.ROOT).contains(q)) {
              names.add(categories[i]); destinations.add(i);
            }
          }
          for (int i = 0; i < labels.length; i++) {
            if (labels[i].toLowerCase(java.util.Locale.ROOT).contains(q)) {
              names.add(categories[categoryIds[i]] + " / " + labels[i]); destinations.add(categoryIds[i]);
            }
          }
          String[] extra = {"Use system emoji", "Large reactions in chats", "Large reactions in channels", "Prefer video messages", "Message bookmarks", "Plugin Center", "Chat folders", "Mini folders", "Folder badges", "Sticker & emoji manager", "Global GIF search", "Advanced global message search", "Time format", "Chat wallpaper", "Red Liquid Glass"};
          int[] extraDest = {4,4,4,7,9,-2,2,2,2,3,3,9,4,4,4};
          for (int i = 0; i < extra.length; i++) {
            if (extra[i].toLowerCase(java.util.Locale.ROOT).contains(q)) {
              names.add(extra[i]); destinations.add(extraDest[i]);
            }
          }
          if (names.isEmpty()) addMarupXSection(results, "No matching settings", density);
          for (int i = 0; i < names.size(); i++) {
            final int dest = destinations.get(i);
            android.widget.Button row = new android.widget.Button(ctx);
            row.setText(names.get(i));
            row.setTextColor(0xffe6edef);
            styleMarupXMenuRow(row, density);
            row.setOnClickListener(v -> {
              dialog.dismiss();
              if (dest == -2) MarupXPluginCenter.show(ctx, tdlib, () -> showMarupXSettings(view, -1));
              else showMarupXSettings(view, dest);
            });
            results.addView(row);
          }
        }
        public void afterTextChanged(android.text.Editable text) {}
      });
      addMarupXSection(panel, "PERSONALIZATION", density);
      android.widget.Button menuAppearance = new android.widget.Button(ctx);
      menuAppearance.setText("Menu appearance  ›");
      menuAppearance.setCompoundDrawablesRelative(marupxRowIcon(ctx, android.R.drawable.ic_menu_preferences), null, null, null);
      menuAppearance.setCompoundDrawablePadding(pad);
      menuAppearance.setTextColor(0xffe6edef);
      styleMarupXMenuRow(menuAppearance, density);
      menuAppearance.setOnClickListener(v -> showMarupXMenuPreferences(ctx, () -> {
        dialog.dismiss();
        showMarupXSettings(view, -1);
      }));
      panel.addView(menuAppearance);
      addMarupXMenuDivider(panel, density);
      java.util.ArrayList<Integer> menuOrder = new java.util.ArrayList<>();
      for (int i = 0; i < categories.length; i++) menuOrder.add(i);
      if (menuPrefs.getBoolean("alphabetical", false)) {
        java.util.Collections.sort(menuOrder, (left, right) -> categories[left].compareToIgnoreCase(categories[right]));
      }
      addMarupXSection(panel, "SETTINGS", density);
      for (int index : menuOrder) {
        final int destination = index;
        android.widget.Button entry = new android.widget.Button(ctx);
        entry.setText(categories[index] + "  ›");
        entry.setCompoundDrawablesRelative(marupxRowIcon(ctx, categoryIcons[index]), null, null, null);
        entry.setCompoundDrawablePadding(pad);
        entry.setAllCaps(false);
        entry.setTextColor(0xffe6edef);
        entry.setMinHeight(Math.round(48f * density));
        styleMarupXMenuRow(entry, density);
        entry.setOnClickListener(v -> {
          dialog.dismiss();
          showMarupXSettings(view, destination);
        });
        panel.addView(entry);
      addMarupXMenuDivider(panel, density);
      }
    }
    if (category < 0) {
      addMarupXSection(panel, "EXTENSIONS", density);
      android.widget.Button plugins = new android.widget.Button(ctx);
      plugins.setText("Plugin Center  ›");
      plugins.setCompoundDrawablesRelative(marupxRowIcon(ctx, android.R.drawable.ic_menu_manage), null, null, null);
      plugins.setCompoundDrawablePadding(pad);
      plugins.setAllCaps(false);
      plugins.setTextColor(0xffe6edef);
      styleMarupXMenuRow(plugins, density);
      plugins.setOnClickListener(v -> {
        dialog.dismiss();
        MarupXPluginCenter.show(ctx, tdlib, () -> showMarupXSettings(view, -1));
      });
      panel.addView(plugins);
      addMarupXMenuDivider(panel, density);
    }
    if (category >= 0 && category != 12) addMarupXSection(panel, "OPTIONS", density);
    for (int index = 0; index < labels.length; index++) {
      if (category < 0 || categoryIds[index] != category) continue;
      final int option = index;
      android.widget.Switch toggle = new android.widget.Switch(ctx);
      toggle.setText(labels[index]);
      toggle.setTextSize(15f);
      toggle.setTextColor(0xfff0f8ff);
      toggle.setThumbTintList(tint);
      toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}}, new int[] {0xff69202a, 0xff343b40}));
      toggle.setMinHeight(Math.round(48f * density));
      toggle.setSwitchPadding(Math.round(12f * density));
      switch (index) {
        case 4: toggle.setChecked(Settings.instance().needReduceMotion()); break;
        case 5: toggle.setChecked(Settings.instance().showPeerIds()); break;
        case 6: toggle.setChecked(Settings.instance().needHidePhoneNumber()); break;
        case 7: toggle.setChecked(Settings.instance().needUseQuickTranslation()); break;
        case 8: toggle.setChecked(Settings.instance().useBigEmoji()); break;
        case 9: toggle.setChecked(Settings.instance().needAutoplayGIFs()); break;
        case 10: toggle.setChecked(Settings.instance().needSendByEnter()); break;
        case 11: toggle.setChecked(Settings.instance().needHideChatKeyboardOnScroll()); break;
        case 12: toggle.setChecked(Settings.instance().needPreviewChatOnHold()); break;
        case 13: toggle.setChecked(Settings.instance().needGroupMedia()); break;
        case 14: toggle.setChecked(Settings.instance().rememberAlbumSetting()); break;
        case 15: toggle.setChecked(Settings.instance().needSeparateMediaTab()); break;
        case 16: toggle.setChecked(Settings.instance().needChatFontSizeScaling()); break;
        case 17: toggle.setChecked(prefs.getBoolean("silent_send_default", false)); break;
        case 18: toggle.setChecked(prefs.getBoolean("hide_reaction_shortcut", false)); break;
        case 19: toggle.setChecked(Settings.instance().needChatQuickShare()); break;
        case 20: toggle.setChecked(Settings.instance().needChatQuickReply()); break;
        case 21: toggle.setChecked(Settings.instance().startRoundWithRear()); break;
        case 22: toggle.setChecked(Settings.instance().needSaveEditedMediaToGallery()); break;
        case 23: toggle.setChecked(Settings.instance().useSystemFonts()); break;
        case 24: toggle.setChecked(Settings.instance().needOutboundCallsPrompt()); break;
        case 25: toggle.setChecked(Settings.instance().useCustomVibrations()); break;
        case 26: toggle.setChecked(Settings.instance().useInAppBrowser()); break;
        case 27: toggle.setChecked(Settings.instance().needHqRoundVideos()); break;
        case 28: toggle.setChecked(prefs.getBoolean("ghost_hide_reads_groups", false)); break;
        case 29: toggle.setChecked(prefs.getBoolean("ghost_hide_reads_channels", false)); break;
        case 30: toggle.setChecked(prefs.getBoolean("message_select_text", true)); break;
        case 31: toggle.setChecked(prefs.getBoolean("message_hide_share", false)); break;
        case 32: toggle.setChecked(prefs.getBoolean("message_hide_translate", false)); break;
        case 33: toggle.setChecked(prefs.getBoolean("message_group_tools", true)); break;
        case 34: toggle.setChecked(prefs.getBoolean("message_hide_reply", false)); break;
        case 35: toggle.setChecked(prefs.getBoolean("message_hide_link", false)); break;
        case 36: toggle.setChecked(prefs.getBoolean("message_hide_pin", false)); break;
        case 37: toggle.setChecked(prefs.getBoolean("message_hide_edit", false)); break;
        case 38: toggle.setChecked(prefs.getBoolean("message_details", true)); break;
        case 39: toggle.setChecked(prefs.getBoolean("message_bookmarks", true)); break;
        case 40: toggle.setChecked(prefs.getBoolean("composer_hide_camera", false)); break;
        case 41: toggle.setChecked(prefs.getBoolean("composer_hide_scheduled", false)); break;
        case 42: toggle.setChecked(prefs.getBoolean("composer_hide_bot_commands", false)); break;
        case 43: toggle.setChecked(prefs.getBoolean("message_hide_thread", false)); break;
        case 44: toggle.setChecked(prefs.getBoolean("message_hide_stats", false)); break;
        case 45: toggle.setChecked(prefs.getBoolean("message_hide_sticker_set", false)); break;
        case 46: toggle.setChecked(prefs.getBoolean("message_hide_download", false)); break;
        case 47: toggle.setChecked(prefs.getBoolean("message_local_notes", true)); break;
        case 48: toggle.setChecked(prefs.getBoolean("message_read_until", true)); break;
        case 49: toggle.setChecked(prefs.getBoolean("message_repeat_draft", true)); break;
        case 50: toggle.setChecked(prefs.getBoolean("message_copy_ids", true)); break;
        default: toggle.setChecked(prefs.getBoolean(keys[index], index == 0)); break;
      }
      toggle.setOnCheckedChangeListener((button, checked) -> {
        animateMarupXSwitch(toggle);
        if (option == 4) {
          Settings.instance().setReduceMotion(checked);
        } else if (option == 5) {
          prefs.edit().putBoolean("show_peer_ids", checked).apply();
          android.widget.Toast.makeText(ctx, "Reopen the profile to apply.", android.widget.Toast.LENGTH_SHORT).show();
        } else if (option == 6) {
          Settings.instance().setHidePhoneNumber(checked);
          if (setPhoneNumber(tdlib.myUser())) {
            adapter.updateValuedSettingById(R.id.btn_phone);
            adapter.updateValuedSettingById(R.id.btn_changePhoneNumber);
          }
          android.widget.Toast.makeText(ctx, "Local display only; Telegram privacy settings are unchanged.", android.widget.Toast.LENGTH_SHORT).show();
        } else if (option == 7) {
          Settings.instance().setUseQuickTranslation(checked);
        } else if (option == 8) {
          Settings.instance().setUseBigEmoji(checked);
        } else if (option == 9) {
          Settings.instance().setAutoplayGIFs(checked);
        } else if (option == 10) {
          Settings.instance().setNeedSendByEnter(checked);
        } else if (option == 11) {
          Settings.instance().setNeedHideChatKeyboardOnScroll(checked);
        } else if (option == 12) {
          Settings.instance().setNeedPreviewChatsOnHold(checked);
        } else if (option == 13) {
          Settings.instance().setNeedGroupMedia(checked);
        } else if (option == 14) {
          Settings.instance().setRememberAlbumSetting(checked);
        } else if (option == 15) {
          Settings.instance().setNeedSeparateMediaTab(checked);
        } else if (option == 16) {
          Settings.instance().setNeedChatFontSizeScaling(checked);
        } else if (option == 17) {
          prefs.edit().putBoolean("silent_send_default", checked).apply();
        } else if (option == 18) {
          prefs.edit().putBoolean("hide_reaction_shortcut", checked).apply();
          android.widget.Toast.makeText(ctx, "Reopen the chat to refresh the shortcut.", android.widget.Toast.LENGTH_SHORT).show();
        } else if (option == 19) {
          Settings.instance().setDisableChatQuickActions(!checked, !Settings.instance().needChatQuickReply());
        } else if (option == 20) {
          Settings.instance().setDisableChatQuickActions(!Settings.instance().needChatQuickShare(), !checked);
        } else if (option == 21) {
          Settings.instance().setStartRoundWithRear(checked);
        } else if (option == 22) {
          Settings.instance().setSaveEditedMediaToGallery(checked);
        } else if (option == 23) {
          Settings.instance().setUseSystemFonts(checked);
          android.widget.Toast.makeText(ctx, "Restart the app to apply.", android.widget.Toast.LENGTH_SHORT).show();
        } else if (option == 24) {
          Settings.instance().setNeedOutboundCallsPrompt(checked);
        } else if (option == 25) {
          Settings.instance().setUseCustomVibrations(checked);
        } else if (option == 26) {
          Settings.instance().setUseInAppBrowser(checked);
        } else if (option == 27) {
          Settings.instance().setNeedHqRoundVideos(checked);
          if (Settings.instance().needHqRoundVideos() != checked) {
            button.setChecked(Settings.instance().needHqRoundVideos());
          }
        } else if (option >= 28 && option < 51) {
          String[] extraKeys = {"ghost_hide_reads_groups", "ghost_hide_reads_channels", "message_select_text", "message_hide_share", "message_hide_translate", "message_group_tools", "message_hide_reply", "message_hide_link", "message_hide_pin", "message_hide_edit", "message_details", "message_bookmarks", "composer_hide_camera", "composer_hide_scheduled", "composer_hide_bot_commands", "message_hide_thread", "message_hide_stats", "message_hide_sticker_set", "message_hide_download", "message_local_notes", "message_read_until", "message_repeat_draft", "message_copy_ids"};
          prefs.edit().putBoolean(extraKeys[option - 28], checked).apply();
          if (option >= 40 && option <= 42) android.widget.Toast.makeText(ctx, "Reopen the chat to apply.", android.widget.Toast.LENGTH_SHORT).show();
        } else {
          prefs.edit().putBoolean(keys[option], checked).apply();
          if (option == 2) tdlib.refreshMarupXOnline();
          if (option == 0 && android.os.Build.VERSION.SDK_INT >= 33 && context instanceof android.app.Activity) {
            ((android.app.Activity) context).setRecentsScreenshotEnabled(!checked);
          }
        }
      });
      if (option == 0 && android.os.Build.VERSION.SDK_INT < 33) {
        toggle.setEnabled(false);
        toggle.setText(labels[index] + " · unavailable on this Android version");
      }
      toggle.setPadding(pad, Math.round(4f * density), pad, Math.round(4f * density));
      toggle.setBackgroundColor(0xb3111416);
      panel.addView(toggle);
      addMarupXMenuDivider(panel, density);
    }

    if (category == 2 && Settings.instance().chatFoldersEnabled()) {
      android.widget.Button folders = new android.widget.Button(ctx);
      folders.setText("Chat folders · manage and organize ›");
      folders.setTextColor(0xffe6edef);
      styleMarupXMenuRow(folders, density);
      folders.setOnClickListener(v -> {
        dialog.dismiss();
        navigateTo(new SettingsFoldersController(context, tdlib));
      });
      panel.addView(folders);
      addMarupXMenuDivider(panel, density);
      android.widget.Switch mini = new android.widget.Switch(ctx);
      mini.setText("Mini folders · icons only");
      mini.setTextColor(0xffe6edef);
      mini.setChecked(tdlib.settings().chatFolderStyle() == org.thunderdog.challegram.telegram.ChatFolderStyle.ICON_ONLY);
      mini.setOnCheckedChangeListener((v, checked) -> tdlib.settings().setChatFolderStyle(checked ?
        org.thunderdog.challegram.telegram.ChatFolderStyle.ICON_ONLY :
        org.thunderdog.challegram.telegram.ChatFolderStyle.LABEL_AND_ICON));
      panel.addView(mini);
      addMarupXMenuDivider(panel, density);
      android.widget.Switch mutedBadges = new android.widget.Switch(ctx);
      mutedBadges.setText("Folder badges · count muted chats");
      mutedBadges.setTextColor(0xffe6edef);
      mutedBadges.setChecked((tdlib.settings().getChatFolderBadgeFlags() & Settings.BADGE_FLAG_MUTED) != 0);
      mutedBadges.setOnCheckedChangeListener((v, checked) -> {
        int flags = tdlib.settings().getChatFolderBadgeFlags();
        tdlib.settings().setChatFolderBadgeFlags(checked ? flags | Settings.BADGE_FLAG_MUTED : flags & ~Settings.BADGE_FLAG_MUTED);
      });
      panel.addView(mutedBadges);
      addMarupXMenuDivider(panel, density);
    }
    if (category == 3) {
      android.widget.Button stickers = new android.widget.Button(ctx);
      stickers.setText("Sticker & emoji manager ›");
      stickers.setTextColor(0xffe6edef);
      styleMarupXMenuRow(stickers, density);
      stickers.setOnClickListener(v -> {
        dialog.dismiss();
        SettingsStickersAndEmojiController controller = new SettingsStickersAndEmojiController(context, tdlib);
        controller.setArguments(this);
        navigateTo(controller);
      });
      panel.addView(stickers);
      addMarupXMenuDivider(panel, density);
    }
    if (category == 9 || category == 3) {
      android.widget.Button searchMessages = new android.widget.Button(ctx);
      searchMessages.setText(category == 3 ? "Global GIF search ›" : "Advanced global message search ›");
      searchMessages.setTextColor(0xffe6edef);
      styleMarupXMenuRow(searchMessages, density);
      searchMessages.setOnClickListener(v -> showMarupXGlobalSearch(ctx, dialog, category == 3));
      panel.addView(searchMessages);
      addMarupXMenuDivider(panel, density);
    }
    if (category == 9) {
      android.widget.Button saved = new android.widget.Button(ctx);
      saved.setText("Message bookmarks ›");
      saved.setAllCaps(false);
      saved.setTextColor(0xffe6edef);
      styleMarupXMenuRow(saved, density);
      saved.setOnClickListener(v -> showMarupXBookmarks(ctx));
      panel.addView(saved);
      addMarupXMenuDivider(panel, density);
    }
    if (category == 4) {
      android.widget.Button time = new android.widget.Button(ctx);
      time.setText("Time format ›");
      time.setTextColor(0xffe6edef);
      styleMarupXMenuRow(time, density);
      time.setOnClickListener(v -> {
        android.content.SharedPreferences timePrefs = ctx.getSharedPreferences("marupx_time",0);
        new android.app.AlertDialog.Builder(ctx).setTitle("Time format")
          .setSingleChoiceItems(new String[]{"System default","24-hour","12-hour","24-hour with seconds","12-hour with seconds"},timePrefs.getInt("format",0),(d,w)->{
            timePrefs.edit().putInt("format",w).apply();
            d.dismiss();
            android.widget.Toast.makeText(ctx,"Reopen chats or restart to refresh cached timestamps.",android.widget.Toast.LENGTH_LONG).show();
          }).setNegativeButton("Cancel",null).show();
      });
      panel.addView(time);
      addMarupXMenuDivider(panel, density);
      android.widget.Button wallpaper = new android.widget.Button(ctx);
      wallpaper.setText("Chat wallpaper ›");
      wallpaper.setTextColor(0xffe6edef);
      styleMarupXMenuRow(wallpaper, density);
      wallpaper.setOnClickListener(v -> {
        dialog.dismiss();
        MessagesController controller = new MessagesController(context, tdlib);
        controller.setArguments(new MessagesController.Arguments(MessagesController.PREVIEW_MODE_WALLPAPER, null, null));
        navigateTo(controller);
      });
      panel.addView(wallpaper);
      addMarupXMenuDivider(panel, density);
      android.widget.Button glass = new android.widget.Button(ctx);
      glass.setText("Red Liquid Glass · Design controls");
      glass.setAllCaps(false);
      glass.setTextColor(0xffe6edef);
      styleMarupXMenuRow(glass, density);
      glass.setOnClickListener(v -> MarupXGlassControls.show(ctx, () -> {
        dialog.dismiss();
        showMarupXSettings(view, 4);
      }));
      panel.addView(glass);
      addMarupXMenuDivider(panel, density);
    }
    if (category == 4 || category == 7) {
      String[] nativeLabels = category == 4 ? new String[] {"Use system emoji", "Large reactions in chats", "Large reactions in channels"} : new String[] {"Prefer video messages"};
      for (int i = 0; i < nativeLabels.length; i++) {
        final int nativeOption = category == 7 ? 3 : i;
        android.widget.Switch toggle = new android.widget.Switch(ctx);
        toggle.setText(nativeLabels[i]);
        toggle.setTextColor(0xfff0f8ff);
        toggle.setTextSize(15f);
        toggle.setThumbTintList(tint);
        toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}}, new int[] {0xff69202a, 0xff343b40}));
        toggle.setMinHeight(Math.round(48f * density));
        toggle.setChecked(marupxNativeFlag(nativeOption));
        toggle.setOnCheckedChangeListener((button, checked) -> {
        animateMarupXSwitch(toggle);
          switch (nativeOption) {
            case 0: Settings.instance().setUseSystemEmoji(checked); break;
            case 1: Settings.instance().setBigReactionsInChats(checked); break;
            case 2: Settings.instance().setBigReactionsInChannels(checked); break;
            case 3: Settings.instance().setPreferVideoMode(checked); break;
          }
          if (button.isChecked() != marupxNativeFlag(nativeOption)) button.setChecked(marupxNativeFlag(nativeOption));
        });
        toggle.setPadding(pad, Math.round(4f * density), pad, Math.round(4f * density));
      toggle.setBackgroundColor(0xb3111416);
      panel.addView(toggle);
      addMarupXMenuDivider(panel, density);
      }
    }
    if (category == 12) {
      String[] backupActions = {"Export local MarupX preferences", "Import local MarupX preferences"};
      for (int i = 0; i < backupActions.length; i++) {
        final boolean importing = i == 1;
        android.widget.Button action = new android.widget.Button(ctx);
        action.setText(backupActions[i]);
        action.setAllCaps(false);
        action.setTextColor(0xffe6edef);
        styleMarupXMenuRow(action, density);
        action.setOnClickListener(v -> showMarupXBackup(view, dialog, importing));
        panel.addView(action);
      addMarupXMenuDivider(panel, density);
      }
    }
    android.widget.TextView notice = new android.widget.TextView(ctx);
    notice.setText("Ghost Mode cannot guarantee invisibility. Read switches only skip automatic readMessages requests in this app; explicit mark-as-read, other paths, other sessions and server behavior may differ. Secret/protected chats are excluded.");
    notice.setTextColor(0xffc2d4e4);
    notice.setTextSize(12f);
    notice.setPadding(0, pad / 2, 0, pad);
    if (category == 1) {
      String[] activityKeys = {"ghost_hide_all_activity", "ghost_hide_sticker_activity"};
      String[] activityLabels = {"Suppress all outgoing chat activity indicators", "Hide sticker choosing activity"};
      for (int i = 0; i < activityKeys.length; i++) {
        final String key = activityKeys[i];
        android.widget.Switch activity = new android.widget.Switch(ctx);
        activity.setText(activityLabels[i]);
        activity.setTextColor(0xfff0f8ff);
        activity.setPadding(pad, pad, pad, pad);
        activity.setThumbTintList(tint);
        activity.setChecked(prefs.getBoolean(key, false));
        activity.setOnCheckedChangeListener((button, checked) -> prefs.edit().putBoolean(key, checked).apply());
        panel.addView(activity);
      }
      panel.addView(notice);
    }

    String[] links = {"Theme Editor", "Interface options", "Telegram privacy", category < 0 ? "Done" : "Back to MarupX"};
    for (int index = 0; index < links.length; index++) {
      if (index == 0 && category != 4) continue;
      if (index == 1 && category != 4) continue;
      if (index == 2 && category != 0) continue;
      final int option = index;
      android.widget.Button button = new android.widget.Button(ctx);
      button.setText(links[index]);
      button.setAllCaps(false);
      button.setTextColor(0xffd9f4ff);
      button.setTextSize(14f);
      styleMarupXMenuRow(button, density);
      button.setOnClickListener(v -> {
        dialog.dismiss();
        if (option == 0) navigateTo(new SettingsThemeController(context, tdlib));
        else if (option == 1) {
          SettingsThemeController c = new SettingsThemeController(context, tdlib);
          c.setArguments(new SettingsThemeController.Args(SettingsThemeController.MODE_INTERFACE_OPTIONS));
          navigateTo(c);
        } else if (option == 2) navigateTo(new SettingsPrivacyController(context, tdlib));
        else if (option == 3 && category >= 0) showMarupXSettings(view, -1);
      });
      panel.addView(button);
      addMarupXMenuDivider(panel, density);
    }
    android.widget.TextView footer = new android.widget.TextView(ctx);
    footer.setText("Developed by @marup");
    footer.setTextColor(0xff87949b);
    footer.setBackgroundColor(0xb3111416);
    footer.setGravity(android.view.Gravity.CENTER);
    footer.setTextSize(12f);
    footer.setPadding(0, pad * 2, 0, pad);
    panel.addView(footer);
    for (int i = 0; i < panel.getChildCount(); i++) {
      android.view.View child = panel.getChildAt(i);
      if (child instanceof android.widget.Button || child instanceof android.widget.Switch) {
        android.widget.TextView control = (android.widget.TextView) child;
        int height = Math.round((compactMenu ? 48f : 56f) * density);
        control.setMinHeight(height);
        control.setMinimumHeight(height);
        control.setTextSize(largeMenuText ? 17f : 15f);
      }
    }
    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    dialog.setContentView(artworkPage);
    panel.requestFocus();
    if (category >= 0) dialog.setOnCancelListener(d -> showMarupXSettings(view, -1));
    dialog.show();
    android.view.Window window = dialog.getWindow();
    if (window != null) {
      window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xff08090a));
      window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
      window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
      window.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT);
      if (!Settings.instance().needReduceMotion()) {
        panel.setAlpha(0f);
        panel.animate().alpha(1f).setDuration(160L).start();
      }
    }
  }

  @Override
  public void onClick (View v) {
    cancelSupportOpen();
    if (tdlib.ui().handleProfileClick(this, v, v.getId(), tdlib.myUser(), true)) {
      return;
    }
    final int viewId = v.getId();
    if (viewId == MARUPX_SETTINGS_ID) {
      showMarupXSettings(v);
      return;
    }
    if (viewId == R.id.btn_bio) {
      EditBioController c = new EditBioController(context, tdlib);
      c.setArguments(new EditBioController.Arguments(about != null ? about.text : "", 0));
      navigateTo(c);
    } else if (viewId == R.id.btn_birthdate) {
      tdlib.ui().openBirthdateEditor(this, v, TdlibUi.BirthdateOpenOrigin.PROFILE);
    } else if (viewId == R.id.btn_peer_id) {
      long selfId = tdlib.myUserId(true);
      if (selfId == 0) return;

      showOptions(Long.toString(selfId), new int[]{R.id.btn_peer_id_copy}, new String[]{Lang.getString(R.string.Copy)}, null, new int[]{R.drawable.baseline_content_copy_24}, (itemView, id) -> {
        if (id == R.id.btn_peer_id_copy) {
          UI.copyText(Long.toString(selfId), R.string.CopiedMyUserId);
        }
        return true;
      });
    } else if (viewId == R.id.btn_languageSettings) {
      navigateTo(new SettingsLanguageController(context, tdlib));
    } else if (viewId == R.id.btn_notificationSettings) {
      navigateTo(new SettingsNotificationController(context, tdlib));
    } else if (viewId == R.id.btn_callSettings) {
      tdlib.ui().openCallSettings(this);
    } else if (viewId == R.id.btn_devices) {
      navigateTo(new SettingsSessionsController(context, tdlib));
    } else if (viewId == R.id.btn_checkUpdates) {
      openInstallerPage(((AppInstallationUtil.DownloadUrl) ((ListItem) v.getTag()).getData()));
    } else if (viewId == R.id.btn_subscribeToBeta) {
      tdlib.ui().subscribeToBeta(this);
    } else if (viewId == R.id.btn_sourceCodeChanges) {// TODO provide an ability to view changes in PRs if they are present in both builds
      AppBuildInfo appBuildInfo = Settings.instance().getCurrentBuildInformation();
      tdlib.ui().openUrl(this, appBuildInfo.changesUrlFrom(previousBuildInfo), new TdlibUi.UrlOpenParameters().disableInstantView());
    } else if (viewId == R.id.btn_tdlib) {
      viewSourceCode(SourceCodeType.TDLIB);
    } else if (viewId == R.id.btn_sourceCode) {
      AppBuildInfo appBuildInfo = Settings.instance().getCurrentBuildInformation();
      PullRequest specificPullRequest = (PullRequest) ((ListItem) v.getTag()).getData();
      if (specificPullRequest != null) {
        tdlib.ui().openUrl(this, specificPullRequest.getCommitUrl(), new TdlibUi.UrlOpenParameters().disableInstantView());
      } else if (!appBuildInfo.getPullRequests().isEmpty() || appBuildInfo.getTdlibCommitFull() != null) {
        Options.Builder b = new Options.Builder();
        SpannableStringBuilder hint = new SpannableStringBuilder(Lang.getMarkdownString(this, R.string.OpenSourceGuide));
        if (!appBuildInfo.getPullRequests().isEmpty()) {
          hint.append("\n\n");
          hint.append(Lang.pluralBold(R.string.PullRequestsInfo, appBuildInfo.getPullRequests().size()));
        }
        b.info(hint);
        b.item(new OptionItem(R.id.btn_sourceCode, Lang.getCharSequence(R.string.format_commit, BuildConfig.PROJECT_NAME, appBuildInfo.getCommit()), OptionColor.NORMAL, R.drawable.baseline_logo_telegram_24));
        if (appBuildInfo.getTdlibCommitFull() != null) {
          b.item(new OptionItem(R.id.btn_tdlib, Lang.getCharSequence(R.string.format_commit, "TDLib " + Td.tdlibVersion(), Td.tdlibCommitHash()), OptionColor.NORMAL, R.drawable.baseline_tdlib_24));
        }
        b.item(new OptionItem(R.id.btn_openssl, Lang.getCharSequence(R.string.format_commit, "OpenSSL " + BuildConfig.OPENSSL_VERSION_FULL, BuildConfig.OPENSSL_COMMIT), OptionColor.NORMAL, R.drawable.baseline_lock_24));
        b.item(new OptionItem(R.id.btn_tgcalls, Lang.getCharSequence(R.string.format_commit, "tgcalls", BuildConfig.TGCALLS_COMMIT), OptionColor.NORMAL, R.drawable.baseline_phone_in_talk_24));
        b.item(new OptionItem(R.id.btn_webrtc, Lang.getCharSequence(R.string.format_commit, "WebRTC", BuildConfig.WEBRTC_COMMIT), OptionColor.NORMAL, R.drawable.baseline_webrtc_24));
        b.item(new OptionItem(R.id.btn_ffmpeg, Lang.getCharSequence(R.string.format_commit, "FFmpeg", BuildConfig.FFMPEG_COMMIT), OptionColor.NORMAL, R.drawable.baseline_ffmpeg_24));
        if (BuildConfig.WEBP_ENABLED && N.hasBuiltInWebpSupport()) {
          b.item(new OptionItem(R.id.btn_webp, Lang.getCharSequence(R.string.format_commit, "WebP", BuildConfig.WEBP_COMMIT), OptionColor.NORMAL, R.drawable.dotvhs_baseline_webp_24));
        }
        int i = 0;
        for (PullRequest pullRequest : appBuildInfo.getPullRequests()) {
          b.item(new OptionItem(i++, Lang.getString(R.string.format_commit, Lang.getString(R.string.PullRequestCommit, pullRequest.getId()), pullRequest.getCommit()), OptionColor.NORMAL, R.drawable.templarian_baseline_source_merge_24));
        }
        showOptions(b.build(), (view, id) -> {
          if (id == R.id.btn_sourceCode) {
            viewSourceCode(SourceCodeType.TELEGRAM_X);
          } else if (id == R.id.btn_tdlib) {
            viewSourceCode(SourceCodeType.TDLIB);
          } else if (id == R.id.btn_openssl) {
            viewSourceCode(SourceCodeType.OPENSSL);
          } else if (id == R.id.btn_webrtc) {
            viewSourceCode(SourceCodeType.WEBRTC);
          } else if (id == R.id.btn_ffmpeg) {
            viewSourceCode(SourceCodeType.FFMPEG);
          } else if (id == R.id.btn_webp) {
            viewSourceCode(SourceCodeType.WEBP);
          } else if (id == R.id.btn_tgcalls) {
            viewSourceCode(SourceCodeType.TGCALLS);
          } else if (id >= 0 && id < appBuildInfo.getPullRequests().size()) {
            PullRequest pullRequest = appBuildInfo.getPullRequests().get(id);
            tdlib.ui().openUrl(this, pullRequest.getCommitUrl(), new TdlibUi.UrlOpenParameters().disableInstantView());
          }
          return true;
        });
      }
    } else if (viewId == R.id.btn_copyDebug) {
      copyReportDetails();
    } else if (viewId == R.id.btn_themeSettings) {
      navigateTo(new SettingsThemeController(context, tdlib));
    } else if (viewId == R.id.btn_tweakSettings) {
      SettingsThemeController c = new SettingsThemeController(context, tdlib);
      c.setArguments(new SettingsThemeController.Args(SettingsThemeController.MODE_INTERFACE_OPTIONS));
      navigateTo(c);
    } else if (viewId == R.id.btn_chatSettings) {
      navigateTo(new SettingsDataController(context, tdlib));
    } else if (viewId == R.id.btn_privacySettings) {
      navigateTo(new SettingsPrivacyController(context, tdlib));
    } else if (viewId == R.id.btn_help) {
      supportOpen = tdlib.ui().openSupport(this);
    } else if (viewId == R.id.btn_stickerSettingsAndEmoji) {
      SettingsStickersAndEmojiController c = new SettingsStickersAndEmojiController(context, tdlib);
      c.setArguments(this);
      navigateTo(c);
    } else if (viewId == R.id.btn_chatFolders) {
      navigateTo(new SettingsFoldersController(context, tdlib));
    } else if (viewId == R.id.btn_faq) {
      tdlib.ui().openFaq(this);
    } else if (viewId == R.id.btn_privacyPolicy) {
      tdlib.ui().openPrivacyPolicy(this);
    } else if (viewId == R.id.btn_suggestion) {
      ListItem listItem = (ListItem) v.getTag();
      showSuggestionPopup(v, (TdApi.SuggestedAction) listItem.getData());
    } else if (viewId == R.id.btn_build) {
      if (Settings.instance().hasLogsEnabled()) {
        showBuildOptions(true);
      } else {
        tdlib.getTesterLevel(testerLevel -> runOnUiThreadOptional(() ->
          showBuildOptions(testerLevel >= Tdlib.TesterLevel.TESTER)
        ));
      }
    }
  }

  public void showSuggestionPopup (View suggestionView, TdApi.SuggestedAction suggestedAction) {
    if (!Tdlib.isSettingSuggestion(suggestedAction)) {
      return;
    }
    CharSequence info = null;
    IntList ids = new IntList(3);
    StringList titles = new StringList(3);
    IntList colors = new IntList(3);
    IntList icons = new IntList(3);

    switch (suggestedAction.getConstructor()) {
      case TdApi.SuggestedActionCheckPhoneNumber.CONSTRUCTOR: {
        info = Lang.getString(R.string.ReminderCheckPhoneNumberDescription);

        ids.append(R.id.btn_changePhoneNumber);
        titles.append(R.string.ReminderActionChangePhoneNumber);
        colors.append(OptionColor.NORMAL);
        icons.append(R.drawable.baseline_edit_24);

        ids.append(R.id.btn_cancel);
        titles.append(Lang.getString(R.string.ReminderCheckPhoneNumberHide, originalPhoneNumber));
        colors.append(OptionColor.NORMAL);
        icons.append(R.drawable.baseline_check_24);

        ids.append(R.id.btn_info);
        titles.append(R.string.ReminderActionLearnMore);
        colors.append(OptionColor.NORMAL);
        icons.append(R.drawable.baseline_info_24);

        break;
      }
      case TdApi.SuggestedActionCheckPassword.CONSTRUCTOR: {
        info = Lang.getString(R.string.ReminderCheckTfaPasswordDescription);

        ids.append(R.id.btn_2fa);
        titles.append(R.string.ReminderActionVerifyPassword);
        colors.append(OptionColor.BLUE);
        icons.append(R.drawable.mrgrigri_baseline_textbox_password_24);

        ids.append(R.id.btn_cancel);
        titles.append(R.string.ReminderCheckTfaPasswordHide);
        colors.append(OptionColor.NORMAL);
        icons.append(R.drawable.baseline_cancel_24);

        break;
      }
      case TdApi.SuggestedActionSetBirthdate.CONSTRUCTOR: {
        tdlib.ui().openBirthdateEditor(this, suggestionView, TdlibUi.BirthdateOpenOrigin.SUGGESTED_ACTION);
        return;
      }
      case TdApi.SuggestedActionSetLoginEmailAddress.CONSTRUCTOR: {
        tdlib.ui().editLoginEmail(this);
        return;
      }
      default: {
        Td.assertSuggestedAction_17e8d183();
        throw Td.unsupported(suggestedAction);
      }
    }

    showOptions(info, ids.get(), titles.get(), colors.get(), icons.get(), (view, id) -> {
      if (id == R.id.btn_changePhoneNumber) {
        navigateTo(new SettingsPhoneController(context, tdlib));
      } else if (id == R.id.btn_2fa) {
        tdlib.client().send(new TdApi.GetPasswordState(), result -> {
          if (result.getConstructor() == TdApi.PasswordState.CONSTRUCTOR) {
            runOnUiThreadOptional(() -> {
              PasswordController controller = new PasswordController(context, tdlib);
              controller.setArguments(new PasswordController.Args(PasswordController.MODE_CONFIRM, (TdApi.PasswordState) result).setSuccessListener((pwd) -> {
                dismissSuggestion(suggestedAction);
              }));
              navigateTo(controller);
            });
          } else {
            UI.showError(result);
          }
        });
      } else if (id == R.id.btn_info) {
        tdlib.ui().openUrl(this, Lang.getStringSecure(R.string.url_faqPhoneNumber), new TdlibUi.UrlOpenParameters().forceInstantView());
      } else if (id == R.id.btn_cancel) {
        dismissSuggestion(suggestedAction);
      }

      return true;
    });
  }

  private void addSuggestionToList (TdApi.SuggestedAction suggestedAction) {
    if (!Tdlib.isSettingSuggestion(suggestedAction))
      return;
    int index = adapter.indexOfViewByIdReverse(R.id.btn_suggestion);
    if (index != -1) {
      // add separator & item
      adapter.addItems(index + 1,
        new ListItem(ListItem.TYPE_SEPARATOR_FULL),
        newSuggestionItem(suggestedAction)
      );
    } else {
      index = adapter.indexOfViewById(R.id.btn_bio);
      adapter.addItems(index + 2,
        new ListItem(ListItem.TYPE_SHADOW_TOP),
        newSuggestionItem(suggestedAction),
        new ListItem(ListItem.TYPE_SHADOW_BOTTOM)
      );
    }
  }

  private void removeSuggestionFromList (TdApi.SuggestedAction suggestedAction) {
    if (!Tdlib.isSettingSuggestion(suggestedAction))
      return;

    int removalIndex = adapter.indexOfViewByLongId(suggestedAction.getConstructor());
    if (removalIndex == -1)
      return;
    ListItem previousItem = adapter.getItem(removalIndex - 1);
    ListItem nextItem = adapter.getItem(removalIndex + 1);
    if (nextItem == null || previousItem == null)
      return;
    int previousViewType = previousItem.getViewType();
    int nextViewType = nextItem.getViewType();

    switch (nextViewType) {
      case ListItem.TYPE_SHADOW_BOTTOM: {
        if (previousViewType == ListItem.TYPE_SHADOW_TOP) {
          adapter.removeRange(removalIndex - 1, 3);
        } else if (previousViewType == ListItem.TYPE_SEPARATOR) {
          adapter.removeRange(removalIndex - 1, 2);
        }
        break;
      }

      case ListItem.TYPE_SEPARATOR: {
        adapter.removeRange(removalIndex, 2);
        break;
      }
    }
  }

  private void dismissSuggestion (TdApi.SuggestedAction suggestedAction) {
    tdlib.send(new TdApi.HideSuggestedAction(suggestedAction), tdlib.typedOkHandler());
  }

  private void showBuildOptions (boolean allowDebug) {
    final int size = allowDebug ? 3 : 2;
    IntList ids = new IntList(size);
    IntList icons = new IntList(size);
    IntList colors = new IntList(size);
    StringList strings = new StringList(size);

    ids.append(R.id.btn_copyText);
    strings.append(R.string.CopyVersion);
    icons.append(R.drawable.baseline_content_copy_24);
    colors.append(OptionColor.NORMAL);

    if (!Config.SHOW_COPY_REPORT_DETAILS_IN_SETTINGS) {
      ids.append(R.id.btn_copyDebug);
      strings.append(R.string.CopyReportData);
      icons.append(R.drawable.baseline_bug_report_24);
      colors.append(OptionColor.NORMAL);
    }

    boolean notificationError = tdlib.context().getTokenState() == TdlibManager.TokenState.ERROR;
    if (allowDebug || notificationError) {
      ids.append(R.id.btn_pushService);
      strings.append(R.string.PushServices);
      icons.append(notificationError ? R.drawable.baseline_sync_problem_24 : R.drawable.baseline_sync_24);
      colors.append(notificationError ? OptionColor.RED : OptionColor.NORMAL);
    }

    if (allowDebug) {
      ids.append(R.id.btn_tdlib);
      strings.append(R.string.TdlibLogs);
      icons.append(R.drawable.baseline_build_24);
      colors.append(OptionColor.NORMAL);

      ids.append(R.id.btn_build);
      strings.append(R.string.AppLogs);
      icons.append(R.drawable.baseline_build_24);
      colors.append(OptionColor.NORMAL);
      
      ids.append(R.id.btn_experiment);
      strings.append(R.string.ExperimentalSettings);
      icons.append(R.drawable.templarian_baseline_flask_24);
      colors.append(OptionColor.NORMAL);
    }

    SpannableStringBuilder b = new SpannableStringBuilder();
    b.append(Lang.getMarkdownStringSecure(this, R.string.AppSignature, U.getVersionName()));

    showOptions(b, ids.get(), strings.get(), colors.get(), icons.get(), (itemView, id) -> {
      if (id == R.id.btn_copyText) {
        UI.copyText(Lang.getAppBuildAndVersion(tdlib), R.string.CopiedText);
      } else if (id == R.id.btn_copyDebug) {
        copyReportDetails();
      } else if (id == R.id.btn_pushService) {
        SettingsBugController c = new SettingsBugController(context, tdlib);
        c.setArguments(new SettingsBugController.Args(SettingsBugController.Section.PUSH));
        navigateTo(c);
      } else if (id == R.id.btn_build) {
        navigateTo(new SettingsBugController(context, tdlib));
      } else if (id == R.id.btn_tdlib || id == R.id.btn_experiment) {
        boolean isTdlib = id == R.id.btn_tdlib;
        tdlib.getTesterLevel(level -> runOnUiThreadOptional(() -> {
          if (isTdlib) {
            openTdlibLogs(level, null);
          } else {
            openExperimentalSettings(level);
          }
        }));
      }
      return true;
    });
  }

  private void copyReportDetails () {
    String details = U.getUsefulMetadata(tdlib);
    UI.copyText(TD.toExpandableQuoteCopyText(details), R.string.CopiedText);
  }

  @Override
  public void onInstalledStickerSetsUpdated (long[] stickerSetIds, TdApi.StickerType stickerType) {
    if (stickerType.getConstructor() == TdApi.StickerTypeRegular.CONSTRUCTOR || stickerType.getConstructor() == TdApi.StickerTypeCustomEmoji.CONSTRUCTOR) {
      runOnUiThreadOptional(() -> {
        stickerSetsPreloader.reloadStickersIfEqualTypes(stickerType);
        emojiPacksPreloader.reloadStickersIfEqualTypes(stickerType);
      });
    }
  }

  // Stickers preloading

  public interface StickerSetLoadListener {
    void onStickerSetsLoaded (ArrayList<TGStickerSetInfo> stickerSets, TdApi.StickerType type);
  }


  private final StickerSetsPreloader stickerSetsPreloader = new StickerSetsPreloader(this, new TdApi.StickerTypeRegular());
  private final StickerSetsPreloader emojiPacksPreloader = new StickerSetsPreloader(this, new TdApi.StickerTypeCustomEmoji());

  public void addStickerSetListener (boolean isEmoji, StickerSetLoadListener listener) {
    (isEmoji ? emojiPacksPreloader : stickerSetsPreloader).addStickerSetListener(listener);
  }

  public void removeStickerSetListener (boolean isEmoji, StickerSetLoadListener listener) {
    (isEmoji ? emojiPacksPreloader : stickerSetsPreloader).removeStickerSetListener(listener);
  }

  public @Nullable ArrayList<TGStickerSetInfo> getStickerSets (boolean isEmoji) {
    return (isEmoji ? emojiPacksPreloader : stickerSetsPreloader).getStickerSets();
  }

  public int getStickerSetsCount (boolean isEmoji) {
    ArrayList<TGStickerSetInfo> sets = getStickerSets(isEmoji);
    return sets != null ? sets.size() : -1;
  }

  private static class StickerSetsPreloader {
    private final ReferenceList<StickerSetLoadListener> listeners = new ReferenceList<>(false);

    private final ViewController<?> context;
    private final Tdlib tdlib;
    private final TdApi.StickerType type;

    private @Nullable ArrayList<TGStickerSetInfo> allStickerSets;
    private boolean hasPreloadedStickers;

    public StickerSetsPreloader (ViewController<?> context, TdApi.StickerType type) {
      this.context = context;
      this.tdlib = context.tdlib();
      this.type = type;
    }

    public @Nullable ArrayList<TGStickerSetInfo> getStickerSets () {
      return allStickerSets;
    }

    public void reloadStickersIfEqualTypes (TdApi.StickerType type) {
      if (this.type.getConstructor() == type.getConstructor()) {
        allStickerSets = null;
        hasPreloadedStickers = false;
        preloadStickers();
      }
    }

    public void preloadStickers () {
      if (hasPreloadedStickers) {
        return;
      }
      hasPreloadedStickers = true;
      tdlib.client().send(new TdApi.GetInstalledStickerSets(type), object -> {
        if (!context.isDestroyed()) {
          switch (object.getConstructor()) {
            case TdApi.StickerSets.CONSTRUCTOR: {
              TdApi.StickerSetInfo[] stickerSets = ((TdApi.StickerSets) object).sets;
              final ArrayList<TGStickerSetInfo> parsedStickerSets = new ArrayList<>(stickerSets.length);
              for (TdApi.StickerSetInfo stickerSet : stickerSets) {
                parsedStickerSets.add(new TGStickerSetInfo(tdlib, stickerSet));
              }
              parsedStickerSets.trimToSize();
              context.runOnUiThreadOptional(() ->
                setStickerSets(parsedStickerSets)
              );
              break;
            }
            case TdApi.Error.CONSTRUCTOR: {
              UI.showError(object);
              break;
            }
          }
        }
      });
    }

    private void setStickerSets (@Nullable ArrayList<TGStickerSetInfo> stickerSets) {
      this.allStickerSets = stickerSets;
      for (StickerSetLoadListener listener : listeners) {
        listener.onStickerSetsLoaded(stickerSets, type);
      }
    }

    public void addStickerSetListener (StickerSetLoadListener listener) {
      this.listeners.add(listener);
    }

    public void removeStickerSetListener (StickerSetLoadListener listener) {
      this.listeners.remove(listener);
    }
  }
}
