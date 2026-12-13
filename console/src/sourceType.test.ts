import { describe, expect, it } from 'vitest';
import { sourceTypeOf } from './sourceType';

describe('sourceTypeOf', () => {
  it('should_return_the_type_when_the_source_has_a_known_prefix', () => {
    expect(sourceTypeOf('SAT-12')).toBe('SATELLITE');
    expect(sourceTypeOf('GND-3')).toBe('GROUND');
    expect(sourceTypeOf('MOB-7')).toBe('MOBILE');
  });

  it('should_return_unknown_when_the_source_is_missing_or_has_another_prefix', () => {
    expect(sourceTypeOf(null)).toBe('UNKNOWN');
    expect(sourceTypeOf(undefined)).toBe('UNKNOWN');
    expect(sourceTypeOf('XYZ-9')).toBe('UNKNOWN');
    expect(sourceTypeOf('sat-1')).toBe('UNKNOWN');
  });
});
