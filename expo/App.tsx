import AsyncStorage from '@react-native-async-storage/async-storage';
import Constants from 'expo-constants';
import * as Haptics from 'expo-haptics';
import * as ScreenOrientation from 'expo-screen-orientation';
import {StatusBar} from 'expo-status-bar';
import React, {useEffect, useRef, useState} from 'react';
import {
  ActivityIndicator,
  BackHandler,
  Modal,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import {SafeAreaProvider, SafeAreaView} from 'react-native-safe-area-context';
import {WebView} from 'react-native-webview';

const STORAGE_URL_KEY = 'deckhouse_expo_server_url_v1';
const STORAGE_ORIENTATION_KEY = 'deckhouse_expo_orientation_v1';

type OrientationMode = 'auto' | 'portrait' | 'landscape';

const extra = (Constants.expoConfig?.extra ?? {}) as {
  appUrl?: string;
  sharedAppUrl?: string;
};

const DEFAULT_APP_URL =
  extra.sharedAppUrl ||
  extra.appUrl ||
  'https://ais-pre-wd7ilymvhcckwl3ta5sakk-22342659024.asia-northeast1.run.app';

const DEV_APP_URL =
  extra.appUrl ||
  'https://ais-dev-wd7ilymvhcckwl3ta5sakk-22342659024.asia-northeast1.run.app';

export default function App() {
  const webViewRef = useRef<WebView>(null);
  const [tableUrl, setTableUrl] = useState(DEFAULT_APP_URL);
  const [draftUrl, setDraftUrl] = useState(DEFAULT_APP_URL);
  const [orientation, setOrientation] = useState<OrientationMode>('auto');
  const [canGoBack, setCanGoBack] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [settingsOpen, setSettingsOpen] = useState(false);

  useEffect(() => {
    (async () => {
      try {
        const [savedUrl, savedOrientation] = await Promise.all([
          AsyncStorage.getItem(STORAGE_URL_KEY),
          AsyncStorage.getItem(STORAGE_ORIENTATION_KEY),
        ]);
        if (savedUrl) {
          setTableUrl(savedUrl);
          setDraftUrl(savedUrl);
        }
        if (savedOrientation === 'portrait' || savedOrientation === 'landscape' || savedOrientation === 'auto') {
          setOrientation(savedOrientation);
        }
      } catch {
        // Ignore storage read errors on cold start
      }
    })();
  }, []);

  useEffect(() => {
    const applyOrientation = async () => {
      try {
        if (orientation === 'portrait') {
          await ScreenOrientation.lockAsync(ScreenOrientation.OrientationLock.PORTRAIT_UP);
        } else if (orientation === 'landscape') {
          await ScreenOrientation.lockAsync(ScreenOrientation.OrientationLock.LANDSCAPE);
        } else {
          await ScreenOrientation.unlockAsync();
        }
      } catch {
        // Orientation locking may be unsupported in some simulators
      }
    };
    applyOrientation();
  }, [orientation]);

  useEffect(() => {
    if (Platform.OS !== 'android') return;
    const sub = BackHandler.addEventListener('hardwareBackPress', () => {
      if (settingsOpen) {
        setSettingsOpen(false);
        return true;
      }
      if (canGoBack && webViewRef.current) {
        webViewRef.current.goBack();
        return true;
      }
      return false;
    });
    return () => sub.remove();
  }, [canGoBack, settingsOpen]);

  const applyServerUrl = async (nextUrl: string) => {
    const trimmed = nextUrl.trim();
    if (!trimmed) return;
    const normalized = /^https?:\/\//i.test(trimmed) ? trimmed : `http://${trimmed}`;
    setLoadError(null);
    setLoading(true);
    setTableUrl(normalized);
    setDraftUrl(normalized);
    setSettingsOpen(false);
    Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
    try {
      await AsyncStorage.setItem(STORAGE_URL_KEY, normalized);
    } catch {
      // Ignore write errors
    }
  };

  const selectOrientation = async (mode: OrientationMode) => {
    setOrientation(mode);
    Haptics.selectionAsync().catch(() => {});
    try {
      await AsyncStorage.setItem(STORAGE_ORIENTATION_KEY, mode);
    } catch {
      // Ignore write errors
    }
  };

  return (
    <SafeAreaProvider>
      <SafeAreaView style={styles.root} edges={['top', 'left', 'right', 'bottom']}>
        <StatusBar style="light" backgroundColor="#061812" />

        <View style={styles.webContainer}>
          <WebView
            ref={webViewRef}
            source={{uri: tableUrl}}
            style={styles.webview}
            javaScriptEnabled
            domStorageEnabled
            allowsInlineMediaPlayback
            mediaPlaybackRequiresUserAction={false}
            sharedCookiesEnabled
            thirdPartyCookiesEnabled
            onLoadStart={() => {
              setLoading(true);
              setLoadError(null);
            }}
            onLoadEnd={() => setLoading(false)}
            onNavigationStateChange={(nav) => setCanGoBack(nav.canGoBack)}
            onError={(e) => {
              setLoading(false);
              setLoadError(e.nativeEvent.description || 'Unable to reach Club Regale table server.');
            }}
            onHttpError={(e) => {
              if (e.nativeEvent.statusCode >= 500) {
                setLoadError(`Server returned HTTP ${e.nativeEvent.statusCode}`);
              }
            }}
          />

          {loading && !loadError && (
            <View style={styles.loadingOverlay} pointerEvents="none">
              <ActivityIndicator size="large" color="#EED27E" />
              <Text style={styles.loadingText}>Setting the felt table…</Text>
            </View>
          )}

          {loadError && (
            <View style={styles.errorOverlay}>
              <Text style={styles.errorTitle}>Could Not Connect to Table</Text>
              <Text style={styles.errorBody}>{loadError}</Text>
              <Text style={styles.errorUrl}>{tableUrl}</Text>
              <View style={styles.errorActions}>
                <Pressable
                  style={styles.primaryBtn}
                  onPress={() => {
                    setLoadError(null);
                    setLoading(true);
                    webViewRef.current?.reload();
                  }}
                >
                  <Text style={styles.primaryBtnText}>Retry</Text>
                </Pressable>
                <Pressable style={styles.secondaryBtn} onPress={() => setSettingsOpen(true)}>
                  <Text style={styles.secondaryBtnText}>Change URL</Text>
                </Pressable>
              </View>
            </View>
          )}

          <Pressable
            accessibilityLabel="Open phone build settings"
            onPress={() => {
              Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => {});
              setSettingsOpen(true);
            }}
            style={styles.settingsFab}
          >
            <Text style={styles.settingsFabText}>Device</Text>
          </Pressable>
        </View>

        <Modal visible={settingsOpen} transparent animationType="fade" onRequestClose={() => setSettingsOpen(false)}>
          <View style={styles.modalBackdrop}>
            <View style={styles.modalCard}>
              <Text style={styles.modalTitle}>Club Regale Phone Setup</Text>
              <Text style={styles.modalSubtitle}>
                Point this Expo build at your hosted URL or your computer’s local Wi-Fi server.
              </Text>

              <Text style={styles.fieldLabel}>Table URL</Text>
              <TextInput
                value={draftUrl}
                onChangeText={setDraftUrl}
                autoCapitalize="none"
                autoCorrect={false}
                keyboardType="url"
                placeholder="https://... or http://192.168.1.25:3000"
                placeholderTextColor="#64748B"
                style={styles.input}
              />

              <View style={styles.presetRow}>
                <Pressable style={styles.presetBtn} onPress={() => applyServerUrl(DEFAULT_APP_URL)}>
                  <Text style={styles.presetBtnText}>Shared App</Text>
                </Pressable>
                <Pressable style={styles.presetBtn} onPress={() => applyServerUrl(DEV_APP_URL)}>
                  <Text style={styles.presetBtnText}>Dev Preview</Text>
                </Pressable>
              </View>

              <Text style={[styles.fieldLabel, {marginTop: 14}]}>Screen Orientation</Text>
              <View style={styles.presetRow}>
                {(['auto', 'portrait', 'landscape'] as OrientationMode[]).map((mode) => {
                  const active = orientation === mode;
                  return (
                    <Pressable
                      key={mode}
                      style={[styles.presetBtn, active && styles.presetBtnActive]}
                      onPress={() => selectOrientation(mode)}
                    >
                      <Text style={[styles.presetBtnText, active && styles.presetBtnTextActive]}>
                        {mode.charAt(0).toUpperCase() + mode.slice(1)}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <View style={styles.modalFooter}>
                <Pressable style={styles.secondaryBtn} onPress={() => setSettingsOpen(false)}>
                  <Text style={styles.secondaryBtnText}>Close</Text>
                </Pressable>
                <Pressable style={styles.primaryBtn} onPress={() => applyServerUrl(draftUrl)}>
                  <Text style={styles.primaryBtnText}>Connect</Text>
                </Pressable>
              </View>
            </View>
          </View>
        </Modal>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
    backgroundColor: '#061812',
  },
  webContainer: {
    flex: 1,
    position: 'relative',
    backgroundColor: '#061812',
  },
  webview: {
    flex: 1,
    backgroundColor: '#061812',
  },
  loadingOverlay: {
    ...StyleSheet.absoluteFillObject,
    backgroundColor: '#061812',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
  },
  loadingText: {
    color: '#EED27E',
    fontSize: 14,
    fontWeight: '600',
  },
  errorOverlay: {
    ...StyleSheet.absoluteFillObject,
    backgroundColor: '#061812',
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
  },
  errorTitle: {
    color: '#FFFFFF',
    fontSize: 18,
    fontWeight: '700',
    marginBottom: 8,
  },
  errorBody: {
    color: '#CBD5E1',
    fontSize: 13,
    textAlign: 'center',
    marginBottom: 6,
  },
  errorUrl: {
    color: '#EED27E',
    fontSize: 12,
    textAlign: 'center',
    marginBottom: 20,
  },
  errorActions: {
    flexDirection: 'row',
    gap: 12,
  },
  settingsFab: {
    position: 'absolute',
    right: 12,
    bottom: 12,
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: 10,
    backgroundColor: 'rgba(6, 24, 18, 0.88)',
    borderWidth: 1,
    borderColor: 'rgba(238, 210, 126, 0.45)',
  },
  settingsFabText: {
    color: '#EED27E',
    fontSize: 11,
    fontWeight: '700',
  },
  modalBackdrop: {
    flex: 1,
    backgroundColor: 'rgba(0, 0, 0, 0.72)',
    alignItems: 'center',
    justifyContent: 'center',
    padding: 20,
  },
  modalCard: {
    width: '100%',
    maxWidth: 420,
    backgroundColor: '#0D2B20',
    borderRadius: 18,
    borderWidth: 1,
    borderColor: 'rgba(201, 164, 76, 0.4)',
    padding: 20,
  },
  modalTitle: {
    color: '#FFFFFF',
    fontSize: 18,
    fontWeight: '700',
  },
  modalSubtitle: {
    color: '#A7F3D0',
    opacity: 0.8,
    fontSize: 12,
    marginTop: 4,
    marginBottom: 14,
    lineHeight: 18,
  },
  fieldLabel: {
    color: '#EED27E',
    fontSize: 12,
    fontWeight: '600',
    marginBottom: 6,
  },
  input: {
    backgroundColor: '#061812',
    borderWidth: 1,
    borderColor: 'rgba(201, 164, 76, 0.35)',
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 10,
    color: '#FFFFFF',
    fontSize: 13,
    marginBottom: 10,
  },
  presetRow: {
    flexDirection: 'row',
    gap: 8,
  },
  presetBtn: {
    flex: 1,
    paddingVertical: 9,
    borderRadius: 10,
    backgroundColor: '#061812',
    borderWidth: 1,
    borderColor: 'rgba(255, 255, 255, 0.14)',
    alignItems: 'center',
  },
  presetBtnActive: {
    backgroundColor: '#EED27E',
    borderColor: '#EED27E',
  },
  presetBtnText: {
    color: '#E2E8F0',
    fontSize: 12,
    fontWeight: '600',
  },
  presetBtnTextActive: {
    color: '#1A1306',
    fontWeight: '700',
  },
  modalFooter: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
    gap: 10,
    marginTop: 18,
  },
  primaryBtn: {
    backgroundColor: '#EED27E',
    paddingHorizontal: 18,
    paddingVertical: 10,
    borderRadius: 10,
  },
  primaryBtnText: {
    color: '#1A1306',
    fontSize: 13,
    fontWeight: '700',
  },
  secondaryBtn: {
    backgroundColor: 'rgba(255, 255, 255, 0.1)',
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderRadius: 10,
  },
  secondaryBtnText: {
    color: '#FFFFFF',
    fontSize: 13,
    fontWeight: '600',
  },
});
