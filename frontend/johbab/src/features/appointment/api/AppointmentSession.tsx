import { createContext, useContext } from 'react';

// The future authentication provider supplies these values in memory.
export type AppointmentSession = { baseUrl: string; accessToken: string };
export const AppointmentSessionContext = createContext<AppointmentSession | null>(null);
export const useAppointmentSession = () => useContext(AppointmentSessionContext);
