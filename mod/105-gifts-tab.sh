#!/bin/bash
# Astralyou: подарки — КАК У UpGiw / как в родном Telegram 13.4:
# табы «Публикации | Подарки» в профиле + родная сетка с 3D-моделями и
# серийниками. Локальные клоны (gift_native) подмешиваются прямо в
# StarsController.GiftsList, а не в самодеятельные экраны.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

# 1) хелперы в модели
install("AstralyouGifts.java", B + "messenger/")
M = "TMessagesProj/src/main/java/org/telegram/messenger/AstralyouGifts.java"
m = open(M, encoding="utf-8").read()
if "savedNatives" not in m:
    helpers = """
    /** Родные обёртки SavedStarGift для вставки в GiftsList (сетка таба). */
    public static ArrayList<org.telegram.tgnet.tl.TL_stars.SavedStarGift> savedNatives(long uid, int account) {
        ArrayList<org.telegram.tgnet.tl.TL_stars.SavedStarGift> out = new ArrayList<>();
        for (Gift g : list(uid, account)) {
            if (g.hidden) continue;
            org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique u = nativeGift(uid, account, g);
            if (u == null) continue;
            if (u.id == 0) u.id = g.uniqueId;
            org.telegram.tgnet.tl.TL_stars.TL_savedStarGift sg = new org.telegram.tgnet.tl.TL_stars.TL_savedStarGift();
            sg.gift = u;
            sg.date = g.ts > 0 ? (int) (g.ts / 1000L) : (int) (System.currentTimeMillis() / 1000L);
            sg.pinned_to_top = g.pinned;
            sg.unsaved = false;
            sg.name_hidden = false;
            out.add(sg);
        }
        return out;
    }

    /** Показывать ли таб «Подарки» для профиля dialogId (учитывая локальную коллекцию). */
    public static boolean tabVisible(long dialogId, int account) {
        if (dialogId < 0) return false;
        if (!AstralyouLicense.has(ApplicationLoader.applicationContext)) return false;
        long owner = dialogId > 0 ? dialogId : UserConfig.getInstance(account).getClientUserId();
        for (Gift g : list(owner, account)) {
            if (!g.hidden && g.nativeB64 != null && g.nativeB64.length() > 0) return true;
        }
        return false;
    }
"""
    i = m.rstrip().rfind("}")
    m = m[:i] + helpers + m[i:]
    open(M, "w", encoding="utf-8").write(m)
    print("tab: хелперы добавлены")
else:
    print("tab: хелперы уже есть")

# 2) мёрж в StarsController.getProfileGiftsList
STC = B + "ui/Stars/StarsController.java"
c = open(STC, encoding="utf-8").read()
a2 = '''    public GiftsList getProfileGiftsList(long dialogId, boolean create) {
        GiftsList list = giftLists.get(dialogId);
        if (list == null && create) {
            giftLists.put(dialogId, list = new GiftsList(currentAccount, dialogId));
        }
        return list;
    }'''
if "astralyou_merge" in c:
    print("tab: мёрж уже в StarsController")
elif c.count(a2) != 1:
    print("WARNING tab: getProfileGiftsList =", c.count(a2))
else:
    c = c.replace(a2, '''    public GiftsList getProfileGiftsList(long dialogId, boolean create) {
        GiftsList list = giftLists.get(dialogId);
        if (list == null && create) {
            giftLists.put(dialogId, list = new GiftsList(currentAccount, dialogId));
        }
        // astralyou_merge
        try {
            if (list != null && org.telegram.messenger.AstralyouGifts.tabVisible(dialogId, currentAccount)) {
                long astrOwner = dialogId > 0 ? dialogId : UserConfig.getInstance(currentAccount).getClientUserId();
                java.util.HashSet<Long> astrIds = new java.util.HashSet<>();
                for (int ai = 0; ai < list.gifts.size(); ai++) {
                    final TL_stars.SavedStarGift ag = list.gifts.get(ai);
                    if (ag != null && ag.gift != null) astrIds.add(ag.gift.id);
                }
                int added = 0;
                for (TL_stars.SavedStarGift sg : org.telegram.messenger.AstralyouGifts.savedNatives(astrOwner, currentAccount)) {
                    if (sg.gift == null || astrIds.contains(sg.gift.id)) continue;
                    list.gifts.add(0, sg);
                    astrIds.add(sg.gift.id);
                    added++;
                }
                if (added > 0) list.totalCount += added;
            }
        } catch (Throwable ignored) {
        }
        return list;
    }''', 1)
    open(STC, "w", encoding="utf-8").write(c)
    print("tab: мёрж в GiftsList")

# 3) таб «Подарки» показывать и для локальной коллекции
SML = B + "ui/Components/SharedMediaLayout.java"
d = open(SML, encoding="utf-8").read()
a3 = "        boolean hasGifts = giftsContainer != null && (userInfo != null && userInfo.stargifts_count > 0 || info != null && info.stargifts_count > 0);"
if "AstralyouGifts.tabVisible" in d:
    print("tab: видимость уже расширена")
elif d.count(a3) != 1:
    print("WARNING tab: условие =", d.count(a3))
else:
    d = d.replace(a3, '''        boolean hasGifts = giftsContainer != null && (userInfo != null && userInfo.stargifts_count > 0 || info != null && info.stargifts_count > 0
                || org.telegram.messenger.AstralyouGifts.tabVisible(dialog_id, parentFragment != null ? parentFragment.getCurrentAccount() : UserConfig.selectedAccount));''', 1)
    open(SML, "w", encoding="utf-8").write(d)
    print("tab: видимость расширена")
PYDONE
