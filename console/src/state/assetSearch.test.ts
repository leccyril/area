import { describe, expect, it } from 'vitest';
import { MAX_SUGGESTIONS, findAssetIds } from './assetSearch';

const ASSET_IDS = ['AST-00417', 'AST-00041', 'BRV-00417', 'AST-00420'];

describe('asset search', () => {
  it('should_return_nothing_when_query_is_shorter_than_three_characters', () => {
    const matches = findAssetIds(ASSET_IDS, 'as');

    expect(matches).toEqual({ assetIds: [], total: 0 });
  });

  it('should_return_ids_starting_with_the_query_when_three_characters_are_typed', () => {
    const matches = findAssetIds(ASSET_IDS, ' brv ');

    expect(matches).toEqual({ assetIds: ['BRV-00417'], total: 1 });
  });

  it('should_list_ids_starting_with_the_query_before_ids_containing_it', () => {
    const matches = findAssetIds(['XAST-1', ...ASSET_IDS], 'ast');

    expect(matches.assetIds).toEqual(['AST-00041', 'AST-00417', 'AST-00420', 'XAST-1']);
  });

  it('should_find_an_id_by_its_number_when_the_query_is_inside_it', () => {
    const matches = findAssetIds(ASSET_IDS, '417');

    expect(matches.assetIds).toEqual(['AST-00417', 'BRV-00417']);
  });

  it('should_cap_the_suggestions_and_keep_the_total_when_many_ids_match', () => {
    const many = Array.from({ length: 50 }, (_, index) => `AST-${index}`);

    const matches = findAssetIds(many, 'AST');

    expect(matches.assetIds).toHaveLength(MAX_SUGGESTIONS);
    expect(matches.total).toBe(50);
  });
});
