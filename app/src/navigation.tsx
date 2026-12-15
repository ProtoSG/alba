import React from 'react';
import { NavigationContainer, DefaultTheme, type NavigatorScreenParams } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import Ionicons from '@expo/vector-icons/Ionicons';
import type { Assessment, RiskBand } from './api';
import { useAuth } from './auth';
import { GateProvider, useGate } from './gate';
import AuthScreen from './screens/AuthScreen';
import ConsentScreen from './screens/ConsentScreen';
import ContactScreen from './screens/ContactScreen';
import ContentDetailScreen from './screens/ContentDetailScreen';
import FormScreen from './screens/FormScreen';
import HelpResourcesScreen from './screens/HelpResourcesScreen';
import HistoryScreen from './screens/HistoryScreen';
import HomeScreen from './screens/HomeScreen';
import LibraryScreen from './screens/LibraryScreen';
import ProfileScreen from './screens/ProfileScreen';
import ResultScreen from './screens/ResultScreen';
import SettingsScreen from './screens/SettingsScreen';
import { ErrorState, LoadingState, Screen, colors, fonts, useReduceMotion } from './ui';

export type TabParamList = {
  Home: undefined;
  History: undefined;
  Library: { risk?: RiskBand } | undefined;
  Settings: undefined;
};

export type RootStackParamList = {
  Tabs: NavigatorScreenParams<TabParamList> | undefined;
  Form: undefined;
  Resources: { assessment: Assessment };
  Result: { assessment: Assessment };
  Contact: { assessmentId?: string } | undefined;
  ContentDetail: { id: string };
  ProfileEdit: undefined;
};

const Stack = createNativeStackNavigator<RootStackParamList>();
const Tab = createBottomTabNavigator<TabParamList>();
const GateStack = createNativeStackNavigator();
const AuthNav = createNativeStackNavigator();

const theme = { ...DefaultTheme, colors: { ...DefaultTheme.colors, background: colors.canvas, card: colors.canvas, text: colors.ink, primary: colors.primary, border: colors.line } };

// Reduced motion: screens cross-fade instead of sliding.
const makeScreenOptions = (reduced: boolean) => ({
  animation: reduced ? ('fade' as const) : ('default' as const),
  headerShadowVisible: false,
  headerStyle: { backgroundColor: colors.canvas },
  headerTintColor: colors.primary,
  headerTitleStyle: { fontFamily: fonts.bold, color: colors.ink },
  headerBackTitleVisible: false,
  contentStyle: { backgroundColor: colors.canvas },
});

// Vector icons render the same on every platform; Unicode glyphs depended on the system font.
const TAB_LABELS: Record<keyof TabParamList, { title: string; icon: keyof typeof Ionicons.glyphMap }> = {
  Home: { title: 'Inicio', icon: 'home-outline' },
  History: { title: 'Seguimiento', icon: 'stats-chart-outline' },
  Library: { title: 'Contenido', icon: 'library-outline' },
  Settings: { title: 'Ajustes', icon: 'settings-outline' },
};

function Tabs() {
  const headerOptions = makeScreenOptions(useReduceMotion());
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        ...headerOptions,
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.inkSoft,
        tabBarLabelStyle: { fontFamily: fonts.bold, fontSize: 12 },
        tabBarStyle: { backgroundColor: colors.surface, borderTopColor: colors.line, minHeight: 56 },
        tabBarAccessibilityLabel: TAB_LABELS[route.name].title,
        tabBarIcon: ({ color, size }) => <Ionicons name={TAB_LABELS[route.name].icon} size={size} color={color} accessible={false} />,
      })}
    >
      <Tab.Screen name="Home" component={HomeScreen} options={{ title: 'Inicio', headerShown: false }} />
      <Tab.Screen name="History" component={HistoryScreen} options={{ title: 'Seguimiento', tabBarLabel: 'Seguimiento' }} />
      <Tab.Screen name="Library" component={LibraryScreen} options={{ title: 'Contenido', tabBarLabel: 'Contenido' }} />
      <Tab.Screen name="Settings" component={SettingsScreen} options={{ title: 'Ajustes', tabBarLabel: 'Ajustes' }} />
    </Tab.Navigator>
  );
}

function GatedApp({ screenOptions }: { screenOptions: object }) {
  const { step, error, refresh } = useGate();
  if (error) {
    return (
      <Screen>
        <ErrorState message={error} onRetry={() => void refresh()} />
      </Screen>
    );
  }
  if (step === 'loading') return <LoadingState />;
  if (step === 'consent') {
    return (
      <GateStack.Navigator screenOptions={screenOptions}>
        <GateStack.Screen name="Consent" component={ConsentScreen} options={{ headerShown: false }} />
      </GateStack.Navigator>
    );
  }
  if (step === 'profile') {
    return (
      <GateStack.Navigator screenOptions={screenOptions}>
        <GateStack.Screen name="Profile" component={ProfileScreen} options={{ headerShown: false }} />
      </GateStack.Navigator>
    );
  }
  return (
    <Stack.Navigator screenOptions={screenOptions}>
      <Stack.Screen name="Tabs" component={Tabs} options={{ headerShown: false }} />
      <Stack.Screen name="Form" component={FormScreen} options={{ title: 'Evaluación' }} />
      <Stack.Screen name="Resources" component={HelpResourcesScreen} options={{ title: 'Recursos de ayuda', headerBackVisible: false, animation: 'fade' }} />
      <Stack.Screen name="Result" component={ResultScreen} options={{ title: 'Tu resultado', headerBackVisible: false, animation: 'fade' }} />
      <Stack.Screen name="Contact" component={ContactScreen} options={{ title: 'Contacto con Bienestar' }} />
      <Stack.Screen name="ContentDetail" component={ContentDetailScreen} options={{ title: 'Contenido' }} />
      <Stack.Screen name="ProfileEdit" component={ProfileScreen} options={{ title: 'Mi perfil' }} />
    </Stack.Navigator>
  );
}

export default function Navigation() {
  const { user, ready } = useAuth();
  const reduced = useReduceMotion();
  if (!ready) return <LoadingState />;
  const screenOptions = makeScreenOptions(reduced);
  return (
    <NavigationContainer theme={theme}>
      {user ? (
        <GateProvider key={user.userId}>
          <GatedApp screenOptions={screenOptions} />
        </GateProvider>
      ) : (
        <AuthNav.Navigator screenOptions={screenOptions}>
          <AuthNav.Screen name="Auth" component={AuthScreen} options={{ headerShown: false }} />
        </AuthNav.Navigator>
      )}
    </NavigationContainer>
  );
}
