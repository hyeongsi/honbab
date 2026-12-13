import { Stack } from 'expo-router';

export default function RootLayout() {
  return <Stack><Stack.Screen name="index" options={{ headerShown: false }} /><Stack.Screen name="recruitment" options={{ headerShown: false }} /><Stack.Screen name="matching" options={{ headerShown: false }} /><Stack.Screen name="chat" options={{ headerShown: false }} /><Stack.Screen name="my" options={{ headerShown: false }} /></Stack>;
}




