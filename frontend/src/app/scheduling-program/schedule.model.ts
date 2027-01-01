/** A room as the API returns it (`/api/rooms`). */
export interface Room {
  room_id: number;
  name: string;
  capacity: number;
  location?: string | null;
}

/** A programme session as the API returns it (`/api/sessions`); times are ISO strings. */
export interface Session {
  session_id: number;
  event_id?: number | null;
  title: string;
  chair_id?: number | null;
  room_id?: number | null;
  start_time: string;
  end_time: string;
}

/** One column of the weekly schedule. */
export interface WeekDay {
  name: string;
  date: number;
  fullDate: Date;
}
