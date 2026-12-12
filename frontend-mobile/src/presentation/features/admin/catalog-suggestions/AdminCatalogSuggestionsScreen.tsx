/**
 * Catalog suggestions (#563, #568): grapes (with their shares), regions, countries and vineyard altitudes the AI
 * proposed for wines that lack them, each backed by verified web sources, waiting for an administrator or moderator to
 * approve or reject them before they reach the catalog.
 */
import { ScrollView, Text, View } from "react-native";
import { useRouter } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { Sparkles } from "lucide-react-native";
import { proposedValuesOf } from "@/domain/admin/catalogSuggestion";
import { AppHeader } from "@/presentation/components/layout";
import { BrandRefreshControl } from "@/presentation/components/ui/BrandRefreshControl";
import { Button } from "@/presentation/components/ui/Button";
import { EmptyState, Spinner } from "@/presentation/components/ui/Feedback";
import { ADMIN_ROUTE, goBackOr } from "@/presentation/navigation/discoveryNavigation";
import { adminCommunityStyles as styles } from "../../community/AdminCommunityParts";
import { AdminDetailSheet } from "../AdminDetailSheet";
import { AdminPageHero } from "../AdminPageHero";
import { AdminPaginationBar } from "../AdminPaginationBar";
import { AdminQueryError } from "../AdminQueryError";
import { useAdminPullRefresh } from "../useAdminPullRefresh";
import { CatalogSuggestionChoice } from "./CatalogSuggestionChoice";
import { CatalogSuggestionRow } from "./CatalogSuggestionRow";
import { useAdminCatalogSuggestionsViewModel } from "./useAdminCatalogSuggestionsViewModel";

export function AdminCatalogSuggestionsScreen() {
  const vm = useAdminCatalogSuggestionsViewModel();
  const pull = useAdminPullRefresh(vm.list.refetch);
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const { picker } = vm;
  return (
    <View style={styles.screen}>
      <AppHeader
        title={vm.t("admin.catalogSuggestions.shortTitle")}
        showBack
        onBack={() => goBackOr(router, ADMIN_ROUTE)}
      />
      <ScrollView
        contentContainerStyle={[styles.content, { paddingBottom: insets.bottom + 28 }]}
        refreshControl={<BrandRefreshControl refreshing={pull.refreshing} onRefresh={pull.onRefresh} />}
      >
        <AdminPageHero
          title={vm.t("admin.catalogSuggestions.title")}
          subtitle={vm.t("admin.catalogSuggestions.subtitle")}
          icon={Sparkles}
        />
        {vm.list.isError ? (
          <AdminQueryError error={vm.list.error} retry={vm.list.refetch} />
        ) : vm.list.isFetching && !vm.list.currentData ? (
          <Spinner />
        ) : vm.items.length ? (
          <>
            {vm.items.map((suggestion) => (
              <CatalogSuggestionRow
                key={suggestion.id}
                suggestion={suggestion}
                date={vm.formatDate(suggestion.createdAt)}
                busy={vm.busyId === suggestion.id}
                locked={vm.busyId !== null && vm.busyId !== suggestion.id}
                outdated={vm.isOutdated(suggestion.id)}
                onOpenWine={() => vm.openWine(suggestion)}
                onOpenSource={(url) => void vm.openSource(url)}
                onApprove={() => void vm.approve(suggestion)}
                onReject={() => void vm.reject(suggestion)}
              />
            ))}
            <AdminPaginationBar
              page={vm.page}
              onPageChange={vm.setPage}
              totalPages={vm.totalPages}
              totalItems={vm.list.currentData?.totalItems ?? 0}
            />
          </>
        ) : (
          <EmptyState
            compact
            illustration="noWines"
            title={vm.t("admin.catalogSuggestions.emptyTitle")}
            description={vm.t("admin.catalogSuggestions.emptyHelp")}
          />
        )}
      </ScrollView>
      <AdminDetailSheet
        visible={!!picker.suggestion}
        title={vm.t("admin.catalogSuggestions.pickerTitle")}
        subtitle={picker.suggestion?.wineName}
        busy={picker.busy}
        onClose={picker.close}
      >
        {picker.suggestion && (
          <>
            <View style={styles.evidence}>
              <Text style={styles.preview}>
                {vm.t("admin.catalogSuggestions.proposed", {
                  name: proposedValuesOf(picker.suggestion).join(", "),
                })}
              </Text>
              <Text style={styles.help}>{vm.t("admin.catalogSuggestions.pickerHelp")}</Text>
            </View>
            <CatalogSuggestionChoice
              field={picker.suggestion.field}
              country={picker.country}
              onCountryChange={picker.setCountry}
              value={picker.choice}
              onChange={picker.setChoice}
              error={picker.error ?? undefined}
              disabled={picker.busy}
            />
            <Button onPress={() => void picker.confirm()} loading={picker.busy} disabled={picker.busy}>
              {vm.t("admin.catalogSuggestions.approveWithChoice")}
            </Button>
            <Button variant="ghost" disabled={picker.busy} onPress={picker.close}>
              {vm.t("common.cancel")}
            </Button>
          </>
        )}
      </AdminDetailSheet>
    </View>
  );
}
