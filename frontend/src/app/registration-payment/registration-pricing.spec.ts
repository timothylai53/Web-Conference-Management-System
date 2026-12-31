import { DEFAULT_PRICES, PriceList, priceFor } from './registration-pricing';

describe('registration pricing', () => {
  const prices: PriceList = { ...DEFAULT_PRICES, student: 120, attendee: 300, earlyBirdDiscount: 50 };

  it('uses the price list from the server', () => {
    expect(priceFor(prices, 'student', false)).toBe(120);
    expect(priceFor(prices, 'attendee', false)).toBe(300);
  });

  it('takes the early bird discount off', () => {
    expect(priceFor(prices, 'attendee', true)).toBe(250);
  });

  // Registrations saved before the fix may say "professional"
  it('prices older "professional" registrations as attendees', () => {
    expect(priceFor(prices, 'professional', false)).toBe(300);
  });

  it('matches the backend defaults until the list arrives', () => {
    expect(priceFor(DEFAULT_PRICES, 'student', true)).toBe(70);
    expect(DEFAULT_PRICES.currency).toBe('MYR');
  });
});
