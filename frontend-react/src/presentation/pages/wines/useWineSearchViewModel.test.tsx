import { cleanup, act, renderHook } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useWineSearchViewModel } from './useWineSearchViewModel';
import { useWineSearch } from '@hooks/queries/wine/useWineSearch';
import { useLocationCountry } from '@hooks/useLocationCountry';
const lang = vi.hoisted(() => ({ value: 'es-AR' }))
const labels: Record<string, string> = { 'wines.grapeBlend': 'Corte', 'wines.grapeOther': 'Otra' }
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t:(key:string)=>labels[key] ?? key, i18n:{ language: lang.value } }) }));
const motion = vi.hoisted(() => ({ reduced: false }))
vi.mock('@hooks/useReducedMotion', () => ({ useReducedMotion: () => motion.reduced }))
vi.mock('@hooks/queries/wine/useWineSearch', () => ({ useWineSearch: vi.fn() }));
vi.mock('@hooks/useLocationCountry', () => ({ useLocationCountry: vi.fn() }));
const countries = vi.hoisted(() => ({ pending: false }))
vi.mock('@hooks/queries/wine/useCountries', () => ({ useCountries: () => (countries.pending ? { data:undefined,isPending:true } : { data:[{id:'ar',code:'AR',name:'Argentina'},{id:'fr',code:'FR',name:'France'},{id:'de',code:'DE',name:'Alemania'},{id:'bt',code:'BT',name:'Bután'}],isPending:false }) }));
vi.mock('@hooks/queries/wine/useRegions', () => ({ useRegions: () => ({ data:[{id:'v',countryId:'ar',name:'Valle de Uco'},{id:'a',countryId:'ar',name:'Ávila'},{id:'m',countryId:'ar',name:'Mendoza'}] }) }));
vi.mock('@hooks/queries/wine/useGrapeTypes', () => ({ useGrapeTypes: () => ({ data:[{id:'m',name:'Malbec',catchAll:null},{id:'o',name:'Otra',catchAll:'OTHER'},{id:'b',name:'Blend',catchAll:'BLEND'},{id:'c',name:'Cabernet Franc',catchAll:null}] }) }));
vi.mock('@hooks/queries/wine/useWineTypes', () => ({ useWineTypes: () => ({ data:[{code:'RED',value:'red',names:{es:'Tinto',en:'Red'}},{code:'ORANGE',value:'orange',names:{es:'Naranja',en:'Orange'}}] }) }));
afterEach(cleanup);
beforeEach(() => {
 lang.value = 'es-AR';
 countries.pending = false;
 vi.mocked(useWineSearch).mockReturnValue({data:undefined,isLoading:false,isError:false,error:null,refetch:vi.fn()} as unknown as ReturnType<typeof useWineSearch>);
 vi.mocked(useLocationCountry).mockImplementation((_countries,enabled)=>({country:enabled?'Argentina':'',loading:false}));
});
const mount = (path='/wines') => renderHook(()=>useWineSearchViewModel(),{wrapper:({children})=><MemoryRouter initialEntries={[path]}>{children}</MemoryRouter>});
const filters = () => vi.mocked(useWineSearch).mock.calls.at(-1)![1];
const lastCall = () => vi.mocked(useWineSearch).mock.calls.at(-1)!;
const mountWithUrl = (path:string) => renderHook(()=>({vm:useWineSearchViewModel(),location:useLocation()}),{wrapper:({children})=><MemoryRouter initialEntries={[path]}>{children}</MemoryRouter>});
describe('initial wine country',()=>{
 it('shows country names in the interface language and keeps the stored filter value',()=>{lang.value='en-US';const {result}=mount('/wines?country=Alemania');expect(result.current.countryOptions).toContainEqual({value:'Alemania',label:'Germany'});expect(result.current.selectedCountryLabel).toBe('Germany');expect(filters()?.country).toBe('Alemania');});
 it('keeps the stored Spanish country names in the Spanish interface',()=>{const {result}=mount('/wines?country=Alemania');expect(result.current.countryOptions).toContainEqual({value:'Alemania',label:'Alemania'});expect(result.current.selectedCountryLabel).toBe('Alemania');});
 it('applies the resolved country to the actual backend filter',()=>{const {result}=mount();expect(result.current.selectedCountry).toBe('Argentina');expect(filters()?.country).toBe('Argentina');});
 it('respects an explicit country in a shared URL',()=>{const {result}=mount('/wines?country=France&page=2');expect(result.current.selectedCountry).toBe('France');expect(result.current.page).toBe(2);expect(useLocationCountry).toHaveBeenLastCalledWith(expect.any(Array),false);});
 it('waits for location before enabling the catalog query',()=>{vi.mocked(useLocationCountry).mockReturnValue({country:'',loading:true});const {result}=mount();expect(result.current.isLoading).toBe(true);expect(vi.mocked(useWineSearch).mock.calls.at(-1)![4]).toBe(false);});
 it('supports manual browsing if location fails or the country is unknown',()=>{vi.mocked(useLocationCountry).mockReturnValue({country:'',loading:false});const {result}=mount();expect(result.current.locationStatus).toBe('global');expect(filters()?.country).toBeUndefined();expect(vi.mocked(useWineSearch).mock.calls.at(-1)![4]).toBe(true);});
 it('does not overwrite a manual selection with a late location',()=>{vi.mocked(useLocationCountry).mockReturnValue({country:'',loading:true});const {result,rerender}=mount();act(()=>result.current.handleCountryChange('France'));vi.mocked(useLocationCountry).mockReturnValue({country:'Argentina',loading:false});rerender();expect(result.current.selectedCountry).toBe('France');expect(filters()?.country).toBe('France');});
 it('lets the user clear the automatic country and keeps it cleared',()=>{const {result,rerender}=mount();act(()=>result.current.clearFilters());rerender();expect(result.current.selectedCountry).toBe('');expect(filters()?.country).toBeUndefined();expect(useLocationCountry).toHaveBeenLastCalledWith(expect.any(Array),false);});
 it('uses the new country from page zero after browsing a later page',()=>{const {result}=mount('/wines?country=France&page=3');act(()=>result.current.handleCountryChange('Argentina'));expect(result.current.page).toBe(0);expect(filters()?.country).toBe('Argentina');});
});
describe('wine type filter',()=>{
 it('offers the reference catalog types, orange included, and filters by the chosen one',()=>{const {result}=mount();expect(result.current.typeOptions).toEqual([{value:'red',label:'wines.types.red'},{value:'orange',label:'wines.types.orange'}]);act(()=>result.current.handleTypeChange('orange'));expect(filters()?.type).toBe('orange');});
});
describe('page change scroll',()=>{
 beforeEach(()=>{motion.reduced=false;window.scrollTo=vi.fn() as never;});
 it('scrolls smoothly to the top when motion is allowed',()=>{const {result}=mount();act(()=>result.current.handlePageChange(2));expect(window.scrollTo).toHaveBeenCalledWith({top:0,behavior:'smooth'});});
 it('jumps to the top without smooth scrolling under reduced motion',()=>{motion.reduced=true;const {result}=mount();act(()=>result.current.handlePageChange(2));expect(window.scrollTo).toHaveBeenCalledWith({top:0,behavior:'auto'});});
});
describe('filters kept in the URL',()=>{
 it('restores search, type, grape, region and page from a shared or Back URL',()=>{const {result}=mount('/wines?q=reserva&type=red&grape=malbec&country=Argentina&region=Mendoza&page=3');expect(result.current.search).toBe('reserva');expect(result.current.selectedType).toBe('red');expect(result.current.selectedGrape).toBe('Malbec');expect(result.current.selectedRegion).toBe('Mendoza');expect(result.current.page).toBe(3);expect(lastCall()[0]).toBe('reserva');expect(filters()).toEqual({type:'red',grapeVariety:'Malbec',country:'Argentina',region:'Mendoza'});expect(lastCall()[2]).toBe(3);});
 it('requests the linked page even without an explicit country',()=>{const {result}=mount('/wines?page=3');expect(result.current.page).toBe(3);expect(lastCall()[2]).toBe(3);});
 it('treats a malformed page as the first page',()=>{const {result}=mount('/wines?page=abc');expect(result.current.page).toBe(0);expect(lastCall()[2]).toBe(0);});
 it('keeps type and grape when paging and pins the located country',()=>{window.scrollTo=vi.fn() as never;const {result}=mountWithUrl('/wines?type=red&grape=Malbec');act(()=>result.current.vm.handlePageChange(1));expect(result.current.location.search).toBe('?type=red&grape=Malbec&country=Argentina&page=1');expect(filters()).toEqual({type:'red',grapeVariety:'Malbec',country:'Argentina',region:undefined});expect(lastCall()[2]).toBe(1);});
 it('writes every filter change to the URL and returns to the first page',()=>{const {result}=mountWithUrl('/wines?country=France&page=2');act(()=>result.current.vm.handleTypeChange('red'));act(()=>result.current.vm.handleGrapeChange('Malbec'));act(()=>result.current.vm.handleRegionChange('Bordeaux'));expect(result.current.location.search).toBe('?country=France&type=red&grape=Malbec&region=Bordeaux');act(()=>result.current.vm.handleSearchChange('tinto'));expect(result.current.location.search).toBe('?country=France&type=red&grape=Malbec&region=Bordeaux&q=tinto');expect(result.current.vm.page).toBe(0);});
 it('clears every filter and keeps the located country off',()=>{const {result}=mountWithUrl('/wines?q=x&type=red&grape=Malbec&country=France&region=Bordeaux&page=2');act(()=>result.current.vm.clearFilters());expect(result.current.location.search).toBe('?country=');expect(result.current.vm.search).toBe('');expect(result.current.vm.hasActiveFilters).toBe(false);});
 it('reads the legacy search parameter and drops it on the next search',()=>{const {result}=mountWithUrl('/wines?search=syrah&country=');expect(result.current.vm.search).toBe('syrah');act(()=>result.current.vm.handleSearchChange('syrah r'));expect(result.current.location.search).toBe('?country=&q=syrah+r');});
 it('uses an unknown linked grape as search text',()=>{const {result}=mount('/wines?grape=Tannat');expect(result.current.selectedGrape).toBe('');expect(lastCall()[0]).toBe('Tannat');expect(filters()?.grapeVariety).toBeUndefined();});
});
describe('search length limit',()=>{
 it('stops the search at 512 characters and says so',()=>{const {result}=mountWithUrl('/wines?country=');expect(result.current.vm.searchMaxLength).toBe(512);expect(result.current.vm.searchAtLimit).toBe(false);act(()=>result.current.vm.handleSearchChange('a'.repeat(600)));expect(result.current.vm.search).toHaveLength(512);expect(result.current.vm.searchAtLimit).toBe(true);expect(lastCall()[0]).toHaveLength(512);});
 it('cuts an over-long search from a link before requesting it',()=>{const {result}=mount(`/wines?q=${'b'.repeat(700)}`);expect(result.current.search).toHaveLength(512);expect(lastCall()[0]).toHaveLength(512);});
});
describe('localized filter options',()=>{
 it('orders countries by the label in the interface language',()=>{lang.value='en-US';const {result}=mount();expect(result.current.countryOptions.map((o:{label:string})=>o.label)).toEqual(['Argentina','Bhutan','France','Germany']);lang.value='es-AR';const es=mount();expect(es.result.current.countryOptions.map((o:{label:string})=>o.label)).toEqual(['Alemania','Argentina','Bután','Francia']);});
 it('filters by the stored country when a link names it in English',()=>{lang.value='en-US';const {result}=mount('/wines?country=Bhutan');expect(result.current.selectedCountry).toBe('Bután');expect(result.current.selectedCountryLabel).toBe('Bhutan');expect(filters()?.country).toBe('Bután');});
 it('labels the blend and the catch-all grape apart and orders grapes by their label',()=>{const {result}=mount();expect(result.current.grapeOptions).toEqual([{value:'Cabernet Franc',label:'Cabernet Franc'},{value:'Blend',label:'Corte'},{value:'Malbec',label:'Malbec'},{value:'Otra',label:'Otra'}]);});
 it('orders regions by the reading order of the interface language, accents included',()=>{const {result}=mount('/wines?country=Argentina');expect(result.current.regionOptions).toEqual(['Ávila','Mendoza','Valle de Uco']);});
 it('waits for the country list before requesting a country named in a link',()=>{lang.value='en-US';countries.pending=true;mount('/wines?country=Bhutan');expect(vi.mocked(useWineSearch).mock.calls.every((call)=>call[4]===false)).toBe(true);});
});

describe('catalog total', () => {
  const answer = (fields: Record<string, unknown>) => vi.mocked(useWineSearch).mockReturnValue(
    { data: undefined, isLoading: false, isError: false, error: null, refetch: vi.fn(), ...fields } as unknown as ReturnType<typeof useWineSearch>,
  )
  const page = (total: { value: number; exact: boolean }) => ({ wines: [], pagination: { totalItems: total.value, totalPages: 1 }, total })

  it('passes the exactness the server reported', () => {
    answer({ data: page({ value: 21, exact: false }) })
    expect(mount().result.current.catalogTotal).toEqual({ value: 21, exact: false })
  })

  it('shows no count while locating, loading or after an error, instead of zero', () => {
    vi.mocked(useLocationCountry).mockReturnValue({ country: '', loading: true })
    expect(mount().result.current.catalogTotal).toBeNull()
    vi.mocked(useLocationCountry).mockReturnValue({ country: 'Argentina', loading: false })
    answer({ isLoading: true })
    expect(mount().result.current.catalogTotal).toBeNull()
    answer({ isError: true, error: { status: 500 } })
    expect(mount().result.current.catalogTotal).toBeNull()
  })
})
