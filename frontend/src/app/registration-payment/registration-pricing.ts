// The backend sets the real price (GET /api/registrations/prices, RegistrationPricing.java).
// The page only uses this to show the amount before the user registers.

export interface PriceList {
  currency: string;
  student: number;
  attendee: number;
  author: number;
  earlyBirdDiscount: number;
  earlyBirdDays: number;
}

// Same numbers as the backend, shown until the server's list has loaded
export const DEFAULT_PRICES: PriceList = {
  currency: 'MYR',
  student: 100,
  attendee: 250,
  author: 250,
  earlyBirdDiscount: 30,
  earlyBirdDays: 30
};

export function priceFor(prices: PriceList, registrationType: string, earlyBird: boolean): number {
  const fee = registrationType === 'student' ? prices.student
    : registrationType === 'author' ? prices.author
    : prices.attendee;
  return earlyBird ? fee - prices.earlyBirdDiscount : fee;
}
