import { act, cleanup, renderHook as renderBare } from '@testing-library/react';
import type { ReactNode } from 'react';
import { MemoryRouter, useLocation, useNavigate } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useEventsNearbyViewModel } from './useEventsNearbyViewModel';
import { useGeolocation } from '@hooks/useGeolocation';
import { useEvents } from '@hooks/queries/event/useEvents';
import { useDiscoverEvents } from '@hooks/queries/event/useDiscoverEvents';
const lang = vi.hoisted(() => ({ value: 'es-AR' }))
vi.mock('react-i18next',()=>({useTranslation:()=>({t:(key:string)=>key,i18n:{language:lang.value}})}));
vi.mock('@hooks/useDebounce',()=>({useDebounce:(value:string)=>value}));
vi.mock('@hooks/useGeolocation',()=>({useGeolocation:vi.fn()}));
const motion = vi.hoisted(() => ({ reduced: false }))
vi.mock('@hooks/useReducedMotion', () => ({ useReducedMotion: () => motion.reduced }))
vi.mock('@hooks/queries/event/useEvents',()=>({useEvents:vi.fn()}));
vi.mock('@hooks/queries/event/useDiscoverEvents',()=>({useDiscoverEvents:vi.fn()}));
vi.mock('@hooks/queries/wine/useCountries',()=>({useCountries:()=>({data:[{id:'br',name:'Brasil'},{id:'de',name:'Alemania'},{id:'bt',name:'Bután'},{id:'be',name:'Bélgica'}]})}));
vi.mock('@hooks/queries/wine/useRegions',()=>({useRegions:()=>({data:[{id:'s',name:'Serra Gaúcha',countryId:'br'},{id:'a',name:'Alto Vale',countryId:'br'}]})}));
afterEach(cleanup);
const entries = { current: ['/events'] };
function renderHook<T>(callback: () => T) {
 return renderBare(callback, { wrapper: ({ children }: { children: ReactNode }) => <MemoryRouter initialEntries={entries.current}>{children}</MemoryRouter> });
}
beforeEach(()=>{
 lang.value='es-AR';
 entries.current=['/events'];
 window.scrollTo = vi.fn() as never;
 vi.mocked(useGeolocation).mockReturnValue({latitude:0,longitude:0,error:null,loading:false});
 vi.mocked(useEvents).mockReturnValue({data:undefined,isLoading:false,isError:false,error:null,refetch:vi.fn()} as unknown as ReturnType<typeof useEvents>);
 vi.mocked(useDiscoverEvents).mockReturnValue({data:{nearbyEventsFound:true,nearbyEvents:[],otherEvents:[]},isLoading:false,isError:false,error:null,refetch:vi.fn()} as unknown as ReturnType<typeof useDiscoverEvents>);
});
describe('event discovery mode',()=>{
 it('uses coordinates on zero axes and does not fetch the global list',()=>{const {result}=renderHook(()=>useEventsNearbyViewModel());expect(result.current.discoveryMode).toBe('nearby');expect(useDiscoverEvents).toHaveBeenLastCalledWith(0,0,100,0,50,true);expect(useEvents).toHaveBeenLastCalledWith(undefined,0,50,false);});
 it('waits for location without showing global events as nearby',()=>{vi.mocked(useGeolocation).mockReturnValue({latitude:null,longitude:null,error:null,loading:true});const {result}=renderHook(()=>useEventsNearbyViewModel());expect(result.current.isLoading).toBe(true);expect(result.current.discoveryMode).toBe('locating');expect(useEvents).toHaveBeenLastCalledWith(undefined,0,50,false);});
 it('offers an explicit global fallback when location is denied',()=>{vi.mocked(useGeolocation).mockReturnValue({latitude:null,longitude:null,error:'denied',loading:false});const {result}=renderHook(()=>useEventsNearbyViewModel());expect(result.current.discoveryMode).toBe('global');expect(useEvents).toHaveBeenLastCalledWith(undefined,0,50,true);});
 it('labels results from other areas when no nearby event exists',()=>{vi.mocked(useDiscoverEvents).mockReturnValue({data:{nearbyEventsFound:false,nearbyEvents:[],otherEvents:[]},isLoading:false,isError:false,error:null,refetch:vi.fn()} as unknown as ReturnType<typeof useDiscoverEvents>);const {result}=renderHook(()=>useEventsNearbyViewModel());expect(result.current.discoveryMode).toBe('other');});
 it('makes a manual zone explicit and restores nearby mode on clear',()=>{const {result}=renderHook(()=>useEventsNearbyViewModel());act(()=>result.current.setSelectedCountry('France'));expect(result.current.discoveryMode).toBe('filtered');expect(useDiscoverEvents).toHaveBeenLastCalledWith(0,0,100,0,50,false);act(()=>result.current.clearFilters());expect(result.current.discoveryMode).toBe('nearby');expect(result.current.currentPage).toBe(0);});
});

describe('no-nearby-events notice', () => {
  function discoverWith(nearbyEventsFound: boolean, otherEvents: unknown[]) {
    vi.mocked(useDiscoverEvents).mockReturnValue({
      data: { nearbyEventsFound, nearbyEvents: [], otherEvents, message: 'No encontramos eventos cerca de tu zona actualmente.' },
      isLoading: false,
      isError: false,
      error: null,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useDiscoverEvents>)
  }

  it('shows when nothing is nearby but other events are listed', () => {
    discoverWith(false, [{ id: 'far-away' }])
    const { result } = renderHook(() => useEventsNearbyViewModel())

    expect(result.current.showDiscoveryFallback).toBe(true)
  })

  it('stays hidden when there is no other event to list', () => {
    discoverWith(false, [])
    const { result } = renderHook(() => useEventsNearbyViewModel())

    expect(result.current.showDiscoveryFallback).toBe(false)
  })

  it('stays hidden when events are nearby', () => {
    discoverWith(true, [{ id: 'far-away' }])
    const { result } = renderHook(() => useEventsNearbyViewModel())

    expect(result.current.showDiscoveryFallback).toBe(false)
  })
})

describe('filters kept in the URL', () => {
  it('restores search, filters and page from the URL after going Back', () => {
    entries.current = ['/events?search=malbec&type=TASTING&country=Argentina&region=Mendoza&page=2']
    const { result } = renderHook(() => useEventsNearbyViewModel())
    expect(result.current).toMatchObject({ search: 'malbec', selectedType: 'TASTING', selectedCountry: 'Argentina', selectedRegion: 'Mendoza', currentPage: 2 })
    expect(useEvents).toHaveBeenLastCalledWith({ search: 'malbec', type: 'TASTING', country: 'Argentina', region: 'Mendoza' }, 2, 50, true)
  })

  it('writes every change into the URL and resets the page', () => {
    vi.useFakeTimers()
    const { result } = renderHook(() => ({ vm: useEventsNearbyViewModel(), location: useLocation() }))
    act(() => result.current.vm.setSearch('cata'))
    act(() => { vi.advanceTimersByTime(350) })
    vi.useRealTimers()
    act(() => result.current.vm.setSelectedType('TASTING' as never))
    act(() => result.current.vm.setSelectedCountry('Argentina'))
    act(() => result.current.vm.setSelectedRegion('Mendoza'))
    act(() => result.current.vm.goToPage(3))
    expect(result.current.location.search).toBe('?search=cata&type=TASTING&country=Argentina&region=Mendoza&page=3')
    act(() => result.current.vm.setSelectedCountry('Chile'))
    expect(result.current.location.search).toBe('?search=cata&type=TASTING&country=Chile')
  })
})
describe('typing in the search box', () => {
  afterEach(() => { vi.useRealTimers() })

  it('keeps every character typed fast and writes the URL once after a pause', () => {
    vi.useFakeTimers()
    const { result } = renderHook(() => ({ vm: useEventsNearbyViewModel(), location: useLocation() }))
    for (const text of ['c', 'ca', 'cat', 'cata', 'cata ', 'cata l', 'cata li', 'cata lib', 'cata libr', 'cata libre']) {
      act(() => result.current.vm.setSearch(text))
    }
    expect(result.current.vm.search).toBe('cata libre')
    expect(result.current.location.search).toBe('')
    act(() => { vi.advanceTimersByTime(350) })
    expect(result.current.location.search).toBe('?search=cata+libre')
    expect(result.current.vm.search).toBe('cata libre')
    expect(useEvents).toHaveBeenLastCalledWith({ search: 'cata libre', type: undefined, country: undefined, region: undefined }, 0, 50, true)
  })

  it('keeps what is typed while the router is still applying the debounced URL write', () => {
    vi.useFakeTimers()
    const { result } = renderHook(() => ({ vm: useEventsNearbyViewModel(), location: useLocation() }))
    act(() => result.current.vm.setSearch('a'))
    act(() => result.current.vm.setSearch('ab'))
    // The router applies the URL in a transition, so the keystroke lands while the URL still shows the old text.
    act(() => {
      vi.advanceTimersByTime(350)
      result.current.vm.setSearch('abc')
    })
    expect(result.current.vm.search).toBe('abc')
    expect(result.current.location.search).toBe('?search=ab')
    act(() => { vi.advanceTimersByTime(350) })
    expect(result.current.vm.search).toBe('abc')
    expect(result.current.location.search).toBe('?search=abc')
  })

  it('still shows a search that arrives from the URL after a write of its own', () => {
    vi.useFakeTimers()
    const { result } = renderHook(() => ({ vm: useEventsNearbyViewModel(), navigate: useNavigate() }))
    act(() => result.current.vm.setSearch('cata'))
    act(() => { vi.advanceTimersByTime(350) })
    act(() => { void result.current.navigate('/events?search=malbec') })
    expect(result.current.vm.search).toBe('malbec')
  })

  it('follows the URL when filters are cleared, without a late write bringing the text back', () => {
    vi.useFakeTimers()
    entries.current = ['/events?search=malbec']
    const { result } = renderHook(() => ({ vm: useEventsNearbyViewModel(), location: useLocation() }))
    act(() => result.current.vm.setSearch('malbec rosado'))
    act(() => result.current.vm.clearFilters())
    expect(result.current.vm.search).toBe('')
    act(() => { vi.advanceTimersByTime(350) })
    expect(result.current.location.search).toBe('')
    expect(result.current.vm.search).toBe('')
  })
})
describe('page change scroll',()=>{
 beforeEach(()=>{motion.reduced=false;});
 it('scrolls smoothly to the top when motion is allowed',()=>{const {result}=renderHook(()=>useEventsNearbyViewModel());act(()=>result.current.goToPage(1));expect(window.scrollTo).toHaveBeenCalledWith({top:0,behavior:'smooth'});});
 it('jumps to the top without smooth scrolling under reduced motion',()=>{motion.reduced=true;const {result}=renderHook(()=>useEventsNearbyViewModel());act(()=>result.current.goToPage(1));expect(window.scrollTo).toHaveBeenCalledWith({top:0,behavior:'auto'});});
});

describe('country filter labels', () => {
  it('labels countries in the interface language and orders them by that label, while the value stays the stored name', () => {
    lang.value = 'en-US'
    expect(renderHook(() => useEventsNearbyViewModel()).result.current.countryOptions).toEqual([
      { value: 'Bélgica', label: 'Belgium' }, { value: 'Bután', label: 'Bhutan' }, { value: 'Brasil', label: 'Brazil' }, { value: 'Alemania', label: 'Germany' },
    ])
    lang.value = 'es-AR'
    expect(renderHook(() => useEventsNearbyViewModel()).result.current.countryOptions.map((option) => option.label))
      .toEqual(['Alemania', 'Bélgica', 'Brasil', 'Bután'])
  })

  it('orders the regions of the chosen country by name', () => {
    entries.current = ['/events?country=Brasil']
    expect(renderHook(() => useEventsNearbyViewModel()).result.current.regionOptions.map((option) => option.label))
      .toEqual(['Alto Vale', 'Serra Gaúcha'])
  })
})
